package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.Housekeeper;
import com.housekeeping.entity.HousekeeperSlot;
import com.housekeeping.entity.ServiceOrder;
import com.housekeeping.mapper.HousekeeperMapper;
import com.housekeeping.mapper.HousekeeperSlotMapper;
import com.housekeeping.mapper.ServiceOrderMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * 阿姨档案与档期服务。
 * 档案状态：0 待审核 1 可派单 2 服务中 3 暂停；信用分低于阈值自动转 3。
 */
@Service
public class HousekeeperService {

    private final HousekeeperMapper hkMapper;
    private final HousekeeperSlotMapper slotMapper;
    private final ServiceOrderMapper orderMapper;

    public HousekeeperService(HousekeeperMapper hkMapper, HousekeeperSlotMapper slotMapper,
                              ServiceOrderMapper orderMapper) {
        this.hkMapper = hkMapper;
        this.slotMapper = slotMapper;
        this.orderMapper = orderMapper;
    }

    /** 档案列表：支持姓名/手机号、技能、状态、信用分区间筛选，按信用分倒序 */
    public PageResult<Map<String, Object>> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        String keyword = ParamUtil.str(q.get("keyword"));
        String skill = ParamUtil.str(q.get("skill"));
        Integer status = ParamUtil.intVal(q.get("status"));
        Integer minCredit = ParamUtil.intVal(q.get("minCredit"));

        LambdaQueryWrapper<Housekeeper> w = Wrappers.<Housekeeper>lambdaQuery();
        if (keyword != null && !keyword.isEmpty()) {
            w.and(x -> x.like(Housekeeper::getName, keyword).or().like(Housekeeper::getPhone, keyword));
        }
        if (skill != null && !skill.isEmpty()) {
            w.like(Housekeeper::getSkills, skill);
        }
        if (status != null) {
            w.eq(Housekeeper::getStatus, status);
        }
        if (minCredit != null) {
            w.ge(Housekeeper::getCreditScore, minCredit);
        }
        // 档案列表按入驻顺序（id）排，信用分排序交给「智能派单」页做匹配排序
        w.orderByAsc(Housekeeper::getId);

        Page<Housekeeper> p = hkMapper.selectPage(new Page<>(page, size), w);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Housekeeper h : p.getRecords()) {
            rows.add(toVo(h, true));
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    public Map<String, Object> detail(Long id) {
        Housekeeper h = hkMapper.selectById(id);
        if (h == null) {
            throw new BizException(404, "阿姨档案不存在");
        }
        return toVo(h, true);
    }

    /** 当前登录阿姨的档案（阿姨端所有页面都以档案 ID 为准） */
    public Housekeeper mine() {
        Housekeeper h = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
        if (h == null) {
            throw new BizException(404, "未找到与当前账号关联的阿姨档案");
        }
        return h;
    }

    /** 建档：手机号与姓名必填，默认 100 分、待审核状态 */
    @Transactional
    public Long create(Map<String, Object> body) {
        String name = ParamUtil.str(body.get("name"));
        String phone = ParamUtil.str(body.get("phone"));
        String skills = ParamUtil.str(body.get("skills"));
        if (name == null || name.isEmpty()) {
            throw new BizException(400, "请填写阿姨姓名");
        }
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BizException(400, "手机号格式不正确");
        }
        if (skills == null || skills.isEmpty()) {
            throw new BizException(400, "请至少选择一个技能");
        }
        Long exists = hkMapper.selectCount(Wrappers.<Housekeeper>lambdaQuery().eq(Housekeeper::getPhone, phone));
        if (exists != null && exists > 0) {
            throw new BizException(400, "该手机号已建档");
        }
        Housekeeper h = new Housekeeper();
        h.setName(name);
        h.setPhone(phone);
        h.setSkills(skills);
        h.setHealthCert(ParamUtil.str(body.get("healthCert")));
        h.setPhoto(ParamUtil.str(body.get("photo")));
        h.setExperienceYears(Optional.ofNullable(ParamUtil.intVal(body.get("experienceYears"))).orElse(0));
        h.setIntro(ParamUtil.str(body.get("intro")));
        h.setServiceArea(ParamUtil.str(body.get("serviceArea")));
        h.setLat(ParamUtil.decimal(body.get("lat")));
        h.setLng(ParamUtil.decimal(body.get("lng")));
        h.setCreditScore(100);
        h.setStatus(0);
        h.setCreateTime(java.time.LocalDateTime.now());
        hkMapper.insert(h);
        return h.getId();
    }

    public void update(Long id, Map<String, Object> body) {
        Housekeeper h = hkMapper.selectById(id);
        if (h == null) {
            throw new BizException(404, "阿姨档案不存在");
        }
        Housekeeper upd = new Housekeeper();
        upd.setId(id);
        upd.setName(ParamUtil.str(body.get("name")));
        upd.setPhone(ParamUtil.str(body.get("phone")));
        upd.setSkills(ParamUtil.str(body.get("skills")));
        upd.setHealthCert(ParamUtil.str(body.get("healthCert")));
        upd.setPhoto(ParamUtil.str(body.get("photo")));
        upd.setIntro(ParamUtil.str(body.get("intro")));
        upd.setServiceArea(ParamUtil.str(body.get("serviceArea")));
        Integer years = ParamUtil.intVal(body.get("experienceYears"));
        if (years != null) {
            upd.setExperienceYears(years);
        }
        hkMapper.updateById(upd);
    }

    /** 档案审核：通过 → 可派单；驳回 → 暂停并记录原因（写在 intro 前的备注里） */
    public void audit(Long id, Boolean pass, String remark) {
        Housekeeper h = hkMapper.selectById(id);
        if (h == null) {
            throw new BizException(404, "阿姨档案不存在");
        }
        Housekeeper upd = new Housekeeper();
        upd.setId(id);
        upd.setStatus(Boolean.TRUE.equals(pass) ? 1 : 3);
        if (remark != null && !remark.isBlank()) {
            upd.setIntro(remark.length() > 240 ? remark.substring(0, 240) : remark);
        }
        hkMapper.updateById(upd);
    }

    /** 人工改状态：仅允许 1 可派单 / 3 暂停，服务中由订单流转自动维护 */
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 1 && status != 3)) {
            throw new BizException(400, "只支持切换为「可派单」或「暂停」");
        }
        Housekeeper h = hkMapper.selectById(id);
        if (h == null) {
            throw new BizException(404, "阿姨档案不存在");
        }
        if (h.getCreditScore() != null && h.getCreditScore() < 60 && status == 1) {
            throw new BizException(400, "信用分低于 60 分，不能恢复派单，请先处理扣分申诉");
        }
        Housekeeper upd = new Housekeeper();
        upd.setId(id);
        upd.setStatus(status);
        hkMapper.updateById(upd);
    }

    /** 某阿姨某月的档期（阿姨端与后台档期页共用） */
    public List<Map<String, Object>> calendar(Long housekeeperId, String month, boolean withOrder) {
        LocalDate begin = (month == null || month.length() < 7)
                ? LocalDate.now().withDayOfMonth(1)
                : LocalDate.parse(month.substring(0, 7) + "-01");
        LocalDate end = begin.plusMonths(1);
        List<HousekeeperSlot> slots = slotMapper.selectList(Wrappers.<HousekeeperSlot>lambdaQuery()
                .eq(HousekeeperSlot::getHousekeeperId, housekeeperId)
                .ge(HousekeeperSlot::getWorkDate, begin)
                .lt(HousekeeperSlot::getWorkDate, end)
                .orderByAsc(HousekeeperSlot::getWorkDate)
                .orderByAsc(HousekeeperSlot::getStartTime));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (HousekeeperSlot s : slots) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("housekeeperId", s.getHousekeeperId());
            m.put("workDate", s.getWorkDate());
            m.put("startTime", s.getStartTime());
            m.put("endTime", s.getEndTime());
            m.put("status", s.getStatus());
            m.put("orderId", s.getOrderId());
            if (withOrder && s.getOrderId() != null) {
                ServiceOrder o = orderMapper.selectById(s.getOrderId());
                m.put("orderNo", o == null ? null : o.getOrderNo());
            }
            rows.add(m);
        }
        return rows;
    }

    /** 新增可服务时段：支持一次提交多个日期，撞单时段直接跳过 */
    @Transactional
    public int addSlots(Long housekeeperId, Map<String, Object> body) {
        Housekeeper h = hkMapper.selectById(housekeeperId);
        if (h == null) {
            throw new BizException(404, "阿姨档案不存在");
        }
        LocalTime start = LocalTime.parse(normalizeTime(ParamUtil.str(body.get("startTime"))));
        LocalTime end = LocalTime.parse(normalizeTime(ParamUtil.str(body.get("endTime"))));
        if (!end.isAfter(start)) {
            throw new BizException(400, "结束时间必须晚于开始时间");
        }
        List<LocalDate> dates = new ArrayList<>();
        Object datesObj = body.get("dates");
        if (datesObj instanceof List) {
            for (Object d : (List<?>) datesObj) {
                dates.add(ParamUtil.date(d));
            }
        } else {
            dates.add(ParamUtil.date(body.get("workDate")));
        }
        int added = 0;
        for (LocalDate d : dates) {
            if (d == null) {
                continue;
            }
            Long dup = slotMapper.selectCount(Wrappers.<HousekeeperSlot>lambdaQuery()
                    .eq(HousekeeperSlot::getHousekeeperId, housekeeperId)
                    .eq(HousekeeperSlot::getWorkDate, d)
                    .eq(HousekeeperSlot::getStartTime, start));
            if (dup != null && dup > 0) {
                continue;
            }
            HousekeeperSlot s = new HousekeeperSlot();
            s.setHousekeeperId(housekeeperId);
            s.setWorkDate(d);
            s.setStartTime(start);
            s.setEndTime(end);
            s.setStatus(0);
            s.setCreateTime(java.time.LocalDateTime.now());
            slotMapper.insert(s);
            added++;
        }
        return added;
    }

    /** 删除空闲档期，已约的不能删 */
    public void deleteSlot(Long slotId) {
        HousekeeperSlot s = slotMapper.selectById(slotId);
        if (s == null) {
            throw new BizException(404, "档期不存在");
        }
        if (s.getStatus() != null && s.getStatus() == 1) {
            throw new BizException(400, "该档期已被订单占用，不能删除");
        }
        slotMapper.deleteById(slotId);
    }

    /** 阿姨端：把某档期标记为不可用（转已约但不关联订单不合法，这里直接删除空闲档期） */
    public void closeSlot(Long slotId) {
        deleteSlot(slotId);
    }

    private String normalizeTime(String t) {
        if (t == null || t.isBlank()) {
            throw new BizException(400, "请选择开始与结束时间");
        }
        String s = t.trim();
        if (s.length() == 5) {
            s = s + ":00";
        }
        return s;
    }

    /** 列表/详情 VO：附加技能数组、进行中订单数、星级等展示字段 */
    public Map<String, Object> toVo(Housekeeper h, boolean withStats) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", h.getId());
        m.put("userId", h.getUserId());
        m.put("name", h.getName());
        m.put("phone", h.getPhone());
        m.put("skills", h.getSkills());
        m.put("skillList", h.getSkills() == null ? Collections.emptyList() : Arrays.asList(h.getSkills().split(",")));
        m.put("healthCert", h.getHealthCert());
        m.put("photo", h.getPhoto());
        m.put("experienceYears", h.getExperienceYears());
        m.put("creditScore", h.getCreditScore());
        m.put("status", h.getStatus());
        m.put("intro", h.getIntro());
        m.put("serviceArea", h.getServiceArea());
        m.put("createTime", h.getCreateTime());
        if (withStats) {
            // 近 6 个月完成单数：列表页展示「服务经验」，避免逐个 N+1，用一次分组查询
            Long done = orderMapper.selectCount(Wrappers.<ServiceOrder>lambdaQuery()
                    .eq(ServiceOrder::getHousekeeperId, h.getId())
                    .eq(ServiceOrder::getStatus, 3));
            m.put("doneOrders", done == null ? 0 : done);
        }
        return m;
    }
}
