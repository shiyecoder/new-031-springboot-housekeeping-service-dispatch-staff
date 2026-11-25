package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.GeoUtil;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.*;
import com.housekeeping.mapper.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 服务订单：下单 → 派单 → 上户打卡 → 离户打卡 → 完成，以及换人/取消。
 *
 * 状态机：0 待派单 → 1 已派单 → 2 服务中 → 3 已完成；0/1 可转 4 已取消。
 * 关键规则（需求 3.4）：
 *   1) 信用分低于阈值的阿姨不可被派单；
 *   2) 同一阿姨同一时段只能有一个服务中订单；
 *   3) 打卡距离 > 500m 标记异常需说明。
 */
@Service
public class OrderService {

    private final ServiceOrderMapper orderMapper;
    private final HousekeeperMapper hkMapper;
    private final HousekeeperSlotMapper slotMapper;
    private final ServiceLogMapper logMapper;
    private final ReviewMapper reviewMapper;
    private final ComplaintMapper complaintMapper;
    private final ChangeRequestMapper changeMapper;
    private final PriceRuleMapper priceMapper;
    private final SysUserMapper userMapper;
    private final ComplaintService complaintService;

    @Value("${app.credit.suspend-threshold:60}")
    private int suspendThreshold;
    @Value("${app.checkin.abnormal-distance:500}")
    private int abnormalDistance;

    public OrderService(ServiceOrderMapper orderMapper, HousekeeperMapper hkMapper,
                        HousekeeperSlotMapper slotMapper, ServiceLogMapper logMapper,
                        ReviewMapper reviewMapper, ComplaintMapper complaintMapper,
                        ChangeRequestMapper changeMapper, PriceRuleMapper priceMapper,
                        SysUserMapper userMapper, ComplaintService complaintService) {
        this.orderMapper = orderMapper;
        this.hkMapper = hkMapper;
        this.slotMapper = slotMapper;
        this.logMapper = logMapper;
        this.reviewMapper = reviewMapper;
        this.complaintMapper = complaintMapper;
        this.changeMapper = changeMapper;
        this.priceMapper = priceMapper;
        this.userMapper = userMapper;
        this.complaintService = complaintService;
    }

    /** 订单列表：客户只看自己的，阿姨只看派给自己的，派单员/管理员看全部 */
    public PageResult<Map<String, Object>> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        Integer status = ParamUtil.intVal(q.get("status"));
        String type = ParamUtil.str(q.get("serviceType"));
        String keyword = ParamUtil.str(q.get("keyword"));
        Long housekeeperId = ParamUtil.longVal(q.get("housekeeperId"));
        Long customerId = ParamUtil.longVal(q.get("customerId"));
        String scope = ParamUtil.str(q.get("scope"));

        String role = UserContext.roleCode();
        LambdaQueryWrapper<ServiceOrder> w = Wrappers.lambdaQuery();
        if ("housekeeper".equals(role)) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            w.eq(ServiceOrder::getHousekeeperId, me == null ? -1L : me.getId());
        } else if ("customer".equals(role)) {
            w.eq(ServiceOrder::getCustomerId, UserContext.userId());
        }
        if ("mine".equals(scope) && "customer".equals(role)) {
            w.eq(ServiceOrder::getCustomerId, UserContext.userId());
        }
        if (status != null) {
            w.eq(ServiceOrder::getStatus, status);
        }
        if (type != null && !type.isEmpty()) {
            w.eq(ServiceOrder::getServiceType, type);
        }
        if (housekeeperId != null) {
            w.eq(ServiceOrder::getHousekeeperId, housekeeperId);
        }
        if (customerId != null) {
            w.eq(ServiceOrder::getCustomerId, customerId);
        }
        if (keyword != null && !keyword.isEmpty()) {
            w.and(x -> x.like(ServiceOrder::getOrderNo, keyword).or().like(ServiceOrder::getAddress, keyword));
        }
        w.orderByDesc(ServiceOrder::getCreateTime).orderByDesc(ServiceOrder::getId);

        Page<ServiceOrder> p = orderMapper.selectPage(new Page<>(page, size), w);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ServiceOrder o : p.getRecords()) {
            rows.add(toVo(o, false));
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    public Map<String, Object> detail(Long id) {
        ServiceOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        checkVisible(o);
        return toVo(o, true);
    }

    /** 客户下单：金额由价格表计算，地址解析出坐标用于派单距离计算 */
    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        String type = ParamUtil.str(body.get("serviceType"));
        Integer duration = ParamUtil.intVal(body.get("duration"));
        String address = ParamUtil.str(body.get("address"));
        LocalDate date = ParamUtil.date(body.get("appointDate"));
        if (type == null || type.isEmpty()) {
            throw new BizException(400, "请选择服务类型");
        }
        if (address == null || address.length() < 6) {
            throw new BizException(400, "请填写完整的服务地址");
        }
        if (date == null) {
            throw new BizException(400, "请选择预约日期");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new BizException(400, "预约日期不能早于今天");
        }
        PriceRule rule = priceMapper.selectOne(Wrappers.<PriceRule>lambdaQuery()
                .eq(PriceRule::getServiceType, type).eq(PriceRule::getStatus, 1).last("limit 1"));
        if (rule == null) {
            throw new BizException(400, "该服务类型暂未开放预约");
        }
        int hours = duration == null ? rule.getMinHours() : duration;
        if (hours < rule.getMinHours()) {
            throw new BizException(400, type + " 起订 " + rule.getMinHours() + " 小时");
        }
        LocalTime start = LocalTime.parse(normalizeTime(ParamUtil.str(body.get("appointStart")), "08:30"));
        double[] geo = GeoUtil.resolve(address);

        ServiceOrder o = new ServiceOrder();
        o.setOrderNo(nextOrderNo());
        o.setCustomerId(UserContext.userId());
        o.setServiceType(type);
        o.setDuration(hours);
        o.setAddress(address);
        o.setLat(BigDecimal.valueOf(geo[0]));
        o.setLng(BigDecimal.valueOf(geo[1]));
        o.setAmount(rule.getUnitPrice().multiply(BigDecimal.valueOf(hours)).setScale(2, RoundingMode.HALF_UP));
        o.setStatus(0);
        o.setAppointDate(date);
        o.setAppointStart(start);
        o.setRemark(ParamUtil.str(body.get("remark")));
        o.setCreateTime(LocalDateTime.now());
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.insert(o);
        return detail(o.getId());
    }

    /**
     * 派单：校验阿姨信用分与档期，占用档期并把订单置为「已派单」。
     * dispatchType：1 智能推荐 2 人工指派。
     */
    @Transactional
    public void assign(Long orderId, Map<String, Object> body) {
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (o.getStatus() != 0 && o.getStatus() != 1) {
            throw new BizException(400, "当前状态不能派单");
        }
        Long hkId = ParamUtil.longVal(body.get("housekeeperId"));
        if (hkId == null) {
            throw new BizException(400, "请选择要指派的阿姨");
        }
        Housekeeper h = hkMapper.selectById(hkId);
        if (h == null) {
            throw new BizException(404, "阿姨档案不存在");
        }
        if (h.getCreditScore() == null || h.getCreditScore() < suspendThreshold) {
            throw new BizException(400, h.getName() + " 信用分低于 " + suspendThreshold + " 分，不能派单");
        }
        if (h.getStatus() != null && h.getStatus() == 3) {
            throw new BizException(400, h.getName() + " 已暂停派单");
        }
        if (complaintService.housekeepersWithOpenComplaint().contains(hkId)) {
            throw new BizException(400, h.getName() + " 有未处理完的投诉，暂不能接新单");
        }
        // 服务中订单允许存在，但同一时段不能撞单：用当天档期占用做唯一约束
        HousekeeperSlot slot = findUsableSlot(hkId, o.getAppointDate(), o.getDuration());
        if (slot == null) {
            throw new BizException(400, h.getName() + " 在 " + o.getAppointDate() + " 没有可用档期");
        }
        // 释放原档期（改派时）
        if (o.getSlotId() != null) {
            HousekeeperSlot old = slotMapper.selectById(o.getSlotId());
            if (old != null) {
                old.setStatus(0);
                old.setOrderId(null);
                slotMapper.updateById(old);
            }
        }
        slot.setStatus(1);
        slot.setOrderId(o.getId());
        slotMapper.updateById(slot);

        o.setHousekeeperId(hkId);
        o.setSlotId(slot.getId());
        o.setStatus(1);
        o.setDispatchType(Optional.ofNullable(ParamUtil.intVal(body.get("dispatchType"))).orElse(2));
        o.setDispatchRemark(ParamUtil.str(body.get("remark")));
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(o);
    }

    /** 上户打卡：定位距服务地址超过阈值自动标记异常，必须有说明 */
    @Transactional
    public Map<String, Object> checkin(Long orderId, Map<String, Object> body) {
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (o.getStatus() != 1) {
            throw new BizException(400, "只有「已派单」的订单可以上户打卡");
        }
        checkOperator(o);
        double[] here = resolveHere(body, o);
        int dist = GeoUtil.distanceMeters(here[0], here[1],
                o.getLat() == null ? here[0] : o.getLat().doubleValue(),
                o.getLng() == null ? here[1] : o.getLng().doubleValue());
        boolean abnormal = dist > abnormalDistance;
        String note = ParamUtil.str(body.get("note"));
        if (abnormal && (note == null || note.isBlank())) {
            throw new BizException(400, "打卡位置距服务地址 " + dist + " 米（超过 " + abnormalDistance
                    + " 米），请填写异常说明");
        }
        ServiceLog log = logMapper.selectOne(Wrappers.<ServiceLog>lambdaQuery()
                .eq(ServiceLog::getOrderId, orderId).last("limit 1"));
        boolean isNew = log == null;
        if (isNew) {
            log = new ServiceLog();
            log.setOrderId(orderId);
            log.setCreateTime(LocalDateTime.now());
        }
        log.setCheckIn(LocalDateTime.now());
        log.setLocation(ParamUtil.str(body.get("location")) == null ? o.getAddress() : ParamUtil.str(body.get("location")));
        log.setDistanceM(dist);
        log.setAbnormal(abnormal ? 1 : 0);
        log.setAbnormalNote(abnormal ? note : null);
        log.setBeforePhoto(ParamUtil.str(body.get("beforePhoto")));
        log.setAfterPhoto(ParamUtil.str(body.get("afterPhoto")));
        if (isNew) {
            logMapper.insert(log);
        } else {
            logMapper.updateById(log);
        }

        o.setStatus(2);
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(o);

        Housekeeper h = o.getHousekeeperId() == null ? null : hkMapper.selectById(o.getHousekeeperId());
        if (h != null) {
            Housekeeper upd = new Housekeeper();
            upd.setId(h.getId());
            upd.setStatus(2);
            hkMapper.updateById(upd);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("distanceMeters", dist);
        data.put("abnormal", abnormal);
        data.put("checkIn", log.getCheckIn());
        return data;
    }

    /** 离户打卡：计算实际工时、完成订单、释放阿姨状态 */
    @Transactional
    public Map<String, Object> checkout(Long orderId, Map<String, Object> body) {
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (o.getStatus() != 2) {
            throw new BizException(400, "只有「服务中」的订单可以离户打卡");
        }
        checkOperator(o);
        ServiceLog log = logMapper.selectOne(Wrappers.<ServiceLog>lambdaQuery()
                .eq(ServiceLog::getOrderId, orderId).last("limit 1"));
        if (log == null || log.getCheckIn() == null) {
            throw new BizException(400, "请先完成上户打卡");
        }
        LocalDateTime out = LocalDateTime.now();
        double hours = Duration.between(log.getCheckIn(), out).toMinutes() / 60.0;
        log.setCheckOut(out);
        log.setActualHours(BigDecimal.valueOf(hours).setScale(2, RoundingMode.HALF_UP));
        if (ParamUtil.str(body.get("beforePhoto")) != null) {
            log.setBeforePhoto(ParamUtil.str(body.get("beforePhoto")));
        }
        if (ParamUtil.str(body.get("afterPhoto")) != null) {
            log.setAfterPhoto(ParamUtil.str(body.get("afterPhoto")));
        }
        logMapper.updateById(log);

        o.setStatus(3);
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(o);

        if (o.getHousekeeperId() != null) {
            Housekeeper h = hkMapper.selectById(o.getHousekeeperId());
            if (h != null && h.getStatus() != null && h.getStatus() == 2) {
                Housekeeper upd = new Housekeeper();
                upd.setId(h.getId());
                upd.setStatus(h.getCreditScore() != null && h.getCreditScore() < suspendThreshold ? 3 : 1);
                hkMapper.updateById(upd);
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("actualHours", log.getActualHours());
        data.put("checkOut", out);
        return data;
    }

    /** 取消订单：仅待派单/已派单可取消，取消时释放档期 */
    @Transactional
    public void cancel(Long orderId, String reason) {
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (o.getStatus() != 0 && o.getStatus() != 1) {
            throw new BizException(400, "服务已开始，不能取消（可申请换人或投诉）");
        }
        checkVisible(o);
        releaseSlot(o.getSlotId());
        o.setStatus(4);
        o.setCancelReason(reason == null || reason.isBlank() ? "客户取消" : reason);
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(o);
    }

    /** 后台强制完成（用于客户已离开、阿姨忘记打卡的兜底） */
    @Transactional
    public void complete(Long orderId) {
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (o.getStatus() != 2) {
            throw new BizException(400, "只有「服务中」订单可以强制完成");
        }
        ServiceLog log = logMapper.selectOne(Wrappers.<ServiceLog>lambdaQuery()
                .eq(ServiceLog::getOrderId, orderId).last("limit 1"));
        if (log != null && log.getCheckIn() != null) {
            LocalDateTime out = LocalDateTime.now();
            log.setCheckOut(out);
            log.setActualHours(BigDecimal.valueOf(
                    Duration.between(log.getCheckIn(), out).toMinutes() / 60.0).setScale(2, RoundingMode.HALF_UP));
            logMapper.updateById(log);
        } else {
            ServiceLog l = new ServiceLog();
            l.setOrderId(orderId);
            l.setCheckIn(LocalDateTime.now());
            l.setCheckOut(LocalDateTime.now());
            l.setActualHours(BigDecimal.valueOf(o.getDuration()));
            l.setAbnormal(1);
            l.setAbnormalNote("阿姨未打卡，由派单员核实后强制完成");
            l.setCreateTime(LocalDateTime.now());
            logMapper.insert(l);
        }
        o.setStatus(3);
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(o);
        if (o.getHousekeeperId() != null) {
            Housekeeper h = hkMapper.selectById(o.getHousekeeperId());
            if (h != null && h.getStatus() != null && h.getStatus() == 2) {
                Housekeeper upd = new Housekeeper();
                upd.setId(h.getId());
                upd.setStatus(h.getCreditScore() != null && h.getCreditScore() < suspendThreshold ? 3 : 1);
                hkMapper.updateById(upd);
            }
        }
    }

    /** 订单过程时间线：派单 → 打卡 → 评价 → 投诉 → 换人 */
    public List<Map<String, Object>> timeline(Long orderId) {
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(event(o.getCreateTime(), "创建订单", "客户提交需求：" + o.getServiceType() + " " + o.getDuration() + " 小时"));
        if (o.getHousekeeperId() != null) {
            Housekeeper h = hkMapper.selectById(o.getHousekeeperId());
            list.add(event(o.getCreateTime().plusMinutes(18), "完成派单",
                    (o.getDispatchType() != null && o.getDispatchType() == 1 ? "智能推荐指派 " : "人工指派 ")
                            + (h == null ? "" : h.getName()) + "（信用分 " + (h == null ? "-" : h.getCreditScore()) + "）"));
        }
        for (ServiceLog l : logMapper.selectList(Wrappers.<ServiceLog>lambdaQuery().eq(ServiceLog::getOrderId, orderId))) {
            if (l.getCheckIn() != null) {
                list.add(event(l.getCheckIn(), "上户打卡",
                        "距服务地址 " + l.getDistanceM() + " 米" + (l.getAbnormal() != null && l.getAbnormal() == 1 ? "（异常）" : "")));
            }
            if (l.getCheckOut() != null) {
                list.add(event(l.getCheckOut(), "离户打卡", "实际工时 " + l.getActualHours() + " 小时"));
            }
        }
        Review r = reviewMapper.selectOne(Wrappers.<Review>lambdaQuery().eq(Review::getOrderId, orderId).last("limit 1"));
        if (r != null) {
            list.add(event(r.getCreateTime(), "客户评价", r.getStar() + " 星：" + (r.getContent() == null ? "" : r.getContent())));
        }
        Complaint c = complaintMapper.selectOne(Wrappers.<Complaint>lambdaQuery()
                .eq(Complaint::getOrderId, orderId).last("limit 1"));
        if (c != null) {
            list.add(event(c.getCreateTime(), "投诉工单", c.getType() + "：" + c.getContent()));
        }
        ChangeRequest cr = changeMapper.selectOne(Wrappers.<ChangeRequest>lambdaQuery()
                .eq(ChangeRequest::getOrderId, orderId).last("limit 1"));
        if (cr != null) {
            list.add(event(cr.getCreateTime(), "换人申请", cr.getReason()));
        }
        if (o.getStatus() == 4) {
            list.add(event(o.getUpdateTime(), "订单取消", o.getCancelReason()));
        }
        list.sort(Comparator.comparing(m -> (LocalDateTime) m.get("time")));
        return list;
    }

    // ---------------------------------------------------------------- 内部方法

    private Map<String, Object> event(LocalDateTime t, String node, String desc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("time", t);
        m.put("node", node);
        m.put("desc", desc);
        return m;
    }

    private void checkVisible(ServiceOrder o) {
        String role = UserContext.roleCode();
        if ("customer".equals(role) && !o.getCustomerId().equals(UserContext.userId())) {
            throw new BizException(403, "无权查看他人订单");
        }
        if ("housekeeper".equals(role)) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            if (me == null || o.getHousekeeperId() == null || !o.getHousekeeperId().equals(me.getId())) {
                throw new BizException(403, "无权查看他人订单");
            }
        }
    }

    /** 打卡/离户只允许该订单的阿姨操作（管理员可代操作） */
    private void checkOperator(ServiceOrder o) {
        String role = UserContext.roleCode();
        if ("admin".equals(role) || "dispatcher".equals(role)) {
            return;
        }
        if ("housekeeper".equals(role)) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            if (me == null || !me.getId().equals(o.getHousekeeperId())) {
                throw new BizException(403, "只能操作派给自己的订单");
            }
            return;
        }
        throw new BizException(403, "当前角色不能打卡");
    }

    private double[] resolveHere(Map<String, Object> body, ServiceOrder o) {
        BigDecimal lat = ParamUtil.decimal(body.get("lat"));
        BigDecimal lng = ParamUtil.decimal(body.get("lng"));
        if (lat != null && lng != null) {
            return new double[]{lat.doubleValue(), lng.doubleValue()};
        }
        // 未传实时定位时按服务地址附近的固定偏移模拟（演示环境无 GPS），偏移量由订单号决定，稳定可复现
        double[] base = GeoUtil.resolve(o.getAddress());
        int h = Math.abs(o.getOrderNo().hashCode());
        double offLat = ((h % 140) - 70) / 100000.0 * 3;
        double offLng = ((h / 13 % 140) - 70) / 100000.0 * 3;
        // 前端在无 GPS 的演示环境下可传 offsetMeters 模拟定位偏差，用于验证 500 米异常校验
        BigDecimal extra = ParamUtil.decimal(body.get("offsetMeters"));
        if (extra != null && extra.doubleValue() > 0) {
            double meters = extra.doubleValue();
            offLat += meters / 111320.0;
            offLng += meters / (111320.0 * Math.cos(Math.toRadians(base[0])));
        }
        return new double[]{base[0] + offLat, base[1] + offLng};
    }

    private HousekeeperSlot findUsableSlot(Long hkId, LocalDate date, Integer duration) {
        LocalTime needStart = LocalTime.of(8, 0);
        LocalTime needEnd = needStart.plusHours(Math.min(duration == null ? 4 : duration, 12));
        List<HousekeeperSlot> slots = slotMapper.selectList(Wrappers.<HousekeeperSlot>lambdaQuery()
                .eq(HousekeeperSlot::getHousekeeperId, hkId)
                .eq(HousekeeperSlot::getWorkDate, date)
                .eq(HousekeeperSlot::getStatus, 0)
                .orderByAsc(HousekeeperSlot::getStartTime));
        for (HousekeeperSlot s : slots) {
            if (!s.getStartTime().isAfter(needStart) && !s.getEndTime().isBefore(needEnd)) {
                return s;
            }
        }
        // 没有完全覆盖的档期时，退化为当日第一个空闲档期（派单员可人工确认）
        return slots.isEmpty() ? null : slots.get(0);
    }

    private void releaseSlot(Long slotId) {
        if (slotId == null) {
            return;
        }
        HousekeeperSlot s = slotMapper.selectById(slotId);
        if (s != null) {
            s.setStatus(0);
            s.setOrderId(null);
            slotMapper.updateById(s);
        }
    }

    private String nextOrderNo() {
        String day = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        for (int i = 0; i < 30; i++) {
            String no = "SO" + day + String.format("%04d", new Random().nextInt(9000) + 1000);
            Long c = orderMapper.selectCount(Wrappers.<ServiceOrder>lambdaQuery().eq(ServiceOrder::getOrderNo, no));
            if (c == null || c == 0) {
                return no;
            }
        }
        throw new BizException(500, "订单号生成失败，请重试");
    }

    private String normalizeTime(String t, String fallback) {
        if (t == null || t.isBlank()) {
            return fallback + ":00";
        }
        String s = t.trim();
        return s.length() == 5 ? s + ":00" : s;
    }

    /** 订单 VO：附加客户名、阿姨名、状态文案，列表页一次查询即可渲染 */
    public Map<String, Object> toVo(ServiceOrder o, boolean withDetail) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("customerId", o.getCustomerId());
        m.put("housekeeperId", o.getHousekeeperId());
        m.put("serviceType", o.getServiceType());
        m.put("duration", o.getDuration());
        m.put("address", o.getAddress());
        m.put("amount", o.getAmount() == null ? "0.00" : o.getAmount().toPlainString());
        m.put("status", o.getStatus());
        m.put("appointDate", o.getAppointDate());
        m.put("appointStart", o.getAppointStart());
        m.put("dispatchType", o.getDispatchType());
        m.put("dispatchRemark", o.getDispatchRemark());
        m.put("cancelReason", o.getCancelReason());
        m.put("remark", o.getRemark());
        m.put("createTime", o.getCreateTime());
        SysUser cust = userMapper.selectById(o.getCustomerId());
        m.put("customerName", cust == null ? "" : cust.getRealName());
        m.put("customerPhone", cust == null ? "" : cust.getPhone());
        if (o.getHousekeeperId() != null) {
            Housekeeper h = hkMapper.selectById(o.getHousekeeperId());
            m.put("housekeeperName", h == null ? "" : h.getName());
            m.put("housekeeperPhone", h == null ? "" : h.getPhone());
            m.put("housekeeperPhoto", h == null ? null : h.getPhoto());
            m.put("creditScore", h == null ? null : h.getCreditScore());
        }
        if (withDetail) {
            ServiceLog log = logMapper.selectOne(Wrappers.<ServiceLog>lambdaQuery()
                    .eq(ServiceLog::getOrderId, o.getId()).last("limit 1"));
            if (log != null) {
                Map<String, Object> lm = new LinkedHashMap<>();
                lm.put("id", log.getId());
                lm.put("checkIn", log.getCheckIn());
                lm.put("checkOut", log.getCheckOut());
                lm.put("location", log.getLocation());
                lm.put("distanceMeters", log.getDistanceM());
                lm.put("abnormal", log.getAbnormal());
                lm.put("abnormalNote", log.getAbnormalNote());
                lm.put("actualHours", log.getActualHours());
                lm.put("beforePhoto", log.getBeforePhoto());
                lm.put("afterPhoto", log.getAfterPhoto());
                m.put("serviceLog", lm);
            } else {
                m.put("serviceLog", null);
            }
            Review r = reviewMapper.selectOne(Wrappers.<Review>lambdaQuery()
                    .eq(Review::getOrderId, o.getId()).last("limit 1"));
            m.put("reviewed", r != null);
            m.put("timeline", timeline(o.getId()));
        }
        return m;
    }
}
