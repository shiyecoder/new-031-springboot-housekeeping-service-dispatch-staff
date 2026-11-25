package com.housekeeping.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.Housekeeper;
import com.housekeeping.entity.ServiceOrder;
import com.housekeeping.entity.Settlement;
import com.housekeeping.mapper.HousekeeperMapper;
import com.housekeeping.mapper.ServiceOrderMapper;
import com.housekeeping.mapper.SettlementMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 月度结算：按完成订单金额汇总，平台抽成 15%，阿姨状态为暂停时不结算（暂停结算）。
 * 结算单按「月份 + 阿姨」唯一，重复生成会覆盖统计值而不是插入重复行。
 */
@Service
public class SettlementService {

    private static final BigDecimal RATE = new BigDecimal("0.15");

    private final SettlementMapper settleMapper;
    private final ServiceOrderMapper orderMapper;
    private final HousekeeperMapper hkMapper;

    public SettlementService(SettlementMapper settleMapper, ServiceOrderMapper orderMapper,
                             HousekeeperMapper hkMapper) {
        this.settleMapper = settleMapper;
        this.orderMapper = orderMapper;
        this.hkMapper = hkMapper;
    }

    public PageResult<Map<String, Object>> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        String month = ParamUtil.str(q.get("month"));
        Integer status = ParamUtil.intVal(q.get("status"));

        var w = Wrappers.<Settlement>lambdaQuery();
        if (month != null && !month.isEmpty()) {
            w.eq(Settlement::getMonth, month);
        }
        if (status != null) {
            w.eq(Settlement::getStatus, status);
        }
        if ("housekeeper".equals(UserContext.roleCode())) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            w.eq(Settlement::getHousekeeperId, me == null ? -1L : me.getId());
        }
        w.orderByDesc(Settlement::getMonth).orderByDesc(Settlement::getSettleAmount);
        Page<Settlement> p = settleMapper.selectPage(new Page<>(page, size), w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Settlement s : p.getRecords()) {
            Housekeeper h = hkMapper.selectById(s.getHousekeeperId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("month", s.getMonth());
            m.put("housekeeperId", s.getHousekeeperId());
            m.put("housekeeperName", h == null ? "" : h.getName());
            m.put("creditScore", h == null ? null : h.getCreditScore());
            m.put("orderCount", s.getOrderCount());
            m.put("totalAmount", s.getTotalAmount());
            m.put("commission", s.getCommission());
            m.put("settleAmount", s.getSettleAmount());
            m.put("status", s.getStatus());
            m.put("createTime", s.getCreateTime());
            rows.add(m);
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    /** 生成（或重算）某月结算单：只统计已完成订单 */
    @Transactional
    public int generate(String month) {
        String m = (month == null || month.length() < 7) ? LocalDate.now().minusMonths(1).toString().substring(0, 7) : month;
        LocalDate begin = LocalDate.parse(m + "-01");
        LocalDate end = begin.plusMonths(1);
        List<ServiceOrder> orders = orderMapper.selectList(Wrappers.<ServiceOrder>lambdaQuery()
                .eq(ServiceOrder::getStatus, 3)
                .ge(ServiceOrder::getAppointDate, begin)
                .lt(ServiceOrder::getAppointDate, end));
        Map<Long, List<ServiceOrder>> grouped = new LinkedHashMap<>();
        for (ServiceOrder o : orders) {
            if (o.getHousekeeperId() != null) {
                grouped.computeIfAbsent(o.getHousekeeperId(), k -> new ArrayList<>()).add(o);
            }
        }
        int count = 0;
        for (Map.Entry<Long, List<ServiceOrder>> e : grouped.entrySet()) {
            Housekeeper h = hkMapper.selectById(e.getKey());
            BigDecimal total = e.getValue().stream()
                    .map(ServiceOrder::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal commission = total.multiply(RATE).setScale(2, RoundingMode.HALF_UP);
            BigDecimal settle = total.subtract(commission);

            Settlement exists = settleMapper.selectOne(Wrappers.<Settlement>lambdaQuery()
                    .eq(Settlement::getMonth, m).eq(Settlement::getHousekeeperId, e.getKey()).last("limit 1"));
            Settlement s = exists == null ? new Settlement() : exists;
            s.setMonth(m);
            s.setHousekeeperId(e.getKey());
            s.setOrderCount(e.getValue().size());
            s.setTotalAmount(total);
            s.setCommission(commission);
            s.setSettleAmount(settle);
            if (exists == null || exists.getStatus() == null || exists.getStatus() == 0) {
                s.setStatus(h != null && h.getStatus() != null && h.getStatus() == 3 ? 2 : 0);
            }
            s.setCreateTime(LocalDateTime.now());
            if (exists == null) {
                settleMapper.insert(s);
            } else {
                settleMapper.updateById(s);
            }
            count++;
        }
        return count;
    }

    /** 标记已结算 */
    public void settle(Long id) {
        Settlement s = settleMapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "结算单不存在");
        }
        if (s.getStatus() != null && s.getStatus() == 2) {
            throw new BizException(400, "该阿姨已暂停结算，请先处理投诉或申诉");
        }
        s.setStatus(1);
        settleMapper.updateById(s);
    }
}
