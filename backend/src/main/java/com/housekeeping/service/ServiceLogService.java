package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.Housekeeper;
import com.housekeeping.entity.ServiceLog;
import com.housekeeping.entity.ServiceOrder;
import com.housekeeping.mapper.HousekeeperMapper;
import com.housekeeping.mapper.ServiceLogMapper;
import com.housekeeping.mapper.ServiceOrderMapper;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 打卡记录查询与异常补充说明。
 * 后台按订单号/异常标记筛选；阿姨端只看自己的打卡。
 */
@Service
public class ServiceLogService {

    private final ServiceLogMapper logMapper;
    private final ServiceOrderMapper orderMapper;
    private final HousekeeperMapper hkMapper;

    public ServiceLogService(ServiceLogMapper logMapper, ServiceOrderMapper orderMapper,
                             HousekeeperMapper hkMapper) {
        this.logMapper = logMapper;
        this.orderMapper = orderMapper;
        this.hkMapper = hkMapper;
    }

    public PageResult<Map<String, Object>> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        Integer abnormal = ParamUtil.intVal(q.get("abnormal"));
        String keyword = ParamUtil.str(q.get("keyword"));

        // 先按订单范围收敛（阿姨端只看自己的订单）
        LambdaQueryWrapper<ServiceOrder> ow = Wrappers.lambdaQuery();
        if ("housekeeper".equals(UserContext.roleCode())) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            ow.eq(ServiceOrder::getHousekeeperId, me == null ? -1L : me.getId());
        }
        if (keyword != null && !keyword.isEmpty()) {
            ow.like(ServiceOrder::getOrderNo, keyword);
        }
        List<ServiceOrder> orders = orderMapper.selectList(ow);
        List<Long> ids = new ArrayList<>();
        Map<Long, ServiceOrder> orderMap = new HashMap<>();
        for (ServiceOrder o : orders) {
            ids.add(o.getId());
            orderMap.put(o.getId(), o);
        }
        if (ids.isEmpty()) {
            return PageResult.of(Collections.emptyList(), 0, page, size);
        }
        LambdaQueryWrapper<ServiceLog> w = Wrappers.lambdaQuery();
        w.in(ServiceLog::getOrderId, ids);
        if (abnormal != null) {
            w.eq(ServiceLog::getAbnormal, abnormal);
        }
        w.orderByDesc(ServiceLog::getCheckIn);
        Page<ServiceLog> p = logMapper.selectPage(new Page<>(page, size), w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (ServiceLog l : p.getRecords()) {
            ServiceOrder o = orderMap.get(l.getOrderId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("orderId", l.getOrderId());
            m.put("orderNo", o == null ? "" : o.getOrderNo());
            m.put("serviceType", o == null ? "" : o.getServiceType());
            m.put("address", o == null ? "" : o.getAddress());
            m.put("housekeeperId", o == null ? null : o.getHousekeeperId());
            if (o != null && o.getHousekeeperId() != null) {
                Housekeeper h = hkMapper.selectById(o.getHousekeeperId());
                m.put("housekeeperName", h == null ? "" : h.getName());
            }
            m.put("checkIn", l.getCheckIn());
            m.put("checkOut", l.getCheckOut());
            m.put("location", l.getLocation());
            m.put("distanceMeters", l.getDistanceM());
            m.put("abnormal", l.getAbnormal());
            m.put("abnormalNote", l.getAbnormalNote());
            m.put("actualHours", l.getActualHours());
            m.put("beforePhoto", l.getBeforePhoto());
            m.put("afterPhoto", l.getAfterPhoto());
            // 超时提醒：已上户未离户，且服务时长 + 30 分钟缓冲已过，标记为超时，派单员可据此联系双方
            m.put("duration", o == null ? null : o.getDuration());
            m.put("timeout", isTimeout(l, o));
            rows.add(m);
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    /** 是否超时未离户：未打卡离户 且 当前时间已超过「上户时间 + 服务时长 + 30 分钟」 */
    private boolean isTimeout(ServiceLog l, ServiceOrder o) {
        if (l.getCheckIn() == null || l.getCheckOut() != null) {
            return false;
        }
        int duration = o == null || o.getDuration() == null ? 4 : o.getDuration();
        return l.getCheckIn().plusHours(duration).plusMinutes(30).isBefore(java.time.LocalDateTime.now());
    }

    /** 补充异常说明：超距打卡必须说明，由阿姨或派单员补录 */
    public void noteAbnormal(Long id, String note) {
        ServiceLog l = logMapper.selectById(id);
        if (l == null) {
            throw new BizException(404, "打卡记录不存在");
        }
        if (note == null || note.isBlank()) {
            throw new BizException(400, "请填写异常说明");
        }
        l.setAbnormalNote(note);
        logMapper.updateById(l);
    }

    public List<ServiceLog> byOrder(Long orderId) {
        return logMapper.selectList(Wrappers.<ServiceLog>lambdaQuery()
                .eq(ServiceLog::getOrderId, orderId).orderByDesc(ServiceLog::getCheckIn));
    }
}
