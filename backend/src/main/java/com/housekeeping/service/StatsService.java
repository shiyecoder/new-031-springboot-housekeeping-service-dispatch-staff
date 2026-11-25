package com.housekeeping.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.housekeeping.entity.*;
import com.housekeeping.mapper.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/**
 * 统计看板与报表。
 * 所有指标都从业务表实时汇总（不落统计表，演示数据量下足够），
 * 字段命名与前端图表一一对应，避免前端二次计算。
 */
@Service
public class StatsService {

    private final ServiceOrderMapper orderMapper;
    private final HousekeeperMapper hkMapper;
    private final ServiceLogMapper logMapper;
    private final ComplaintMapper complaintMapper;
    private final ReviewMapper reviewMapper;
    private final CreditService creditService;
    private final SettlementMapper settleMapper;

    public StatsService(ServiceOrderMapper orderMapper, HousekeeperMapper hkMapper,
                        ServiceLogMapper logMapper, ComplaintMapper complaintMapper,
                        ReviewMapper reviewMapper, CreditService creditService,
                        SettlementMapper settleMapper) {
        this.orderMapper = orderMapper;
        this.hkMapper = hkMapper;
        this.logMapper = logMapper;
        this.complaintMapper = complaintMapper;
        this.reviewMapper = reviewMapper;
        this.creditService = creditService;
        this.settleMapper = settleMapper;
    }

    /** 顶部六个统计卡 */
    public Map<String, Object> overview() {
        LocalDate today = LocalDate.now();
        LocalDate monthBegin = today.withDayOfMonth(1);
        List<ServiceOrder> all = orderMapper.selectList(null);
        int monthOrders = 0, inService = 0, pending = 0;
        BigDecimal monthAmount = BigDecimal.ZERO;
        for (ServiceOrder o : all) {
            if (!o.getCreateTime().toLocalDate().isBefore(monthBegin)) {
                monthOrders++;
            }
            if (o.getStatus() != null && o.getStatus() == 2) {
                inService++;
            }
            if (o.getStatus() != null && o.getStatus() == 0) {
                pending++;
            }
            if (o.getStatus() != null && o.getStatus() == 3 && !o.getAppointDate().isBefore(monthBegin)) {
                monthAmount = monthAmount.add(o.getAmount() == null ? BigDecimal.ZERO : o.getAmount());
            }
        }
        Long openComplaints = complaintMapper.selectCount(Wrappers.<Complaint>lambdaQuery()
                .in(Complaint::getStatus, 0, 1));
        Long onlineHk = hkMapper.selectCount(Wrappers.<Housekeeper>lambdaQuery()
                .eq(Housekeeper::getStatus, 1));
        Long pendingAudit = hkMapper.selectCount(Wrappers.<Housekeeper>lambdaQuery()
                .eq(Housekeeper::getStatus, 0));
        Long totalHk = hkMapper.selectCount(null);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("onlineHousekeepers", onlineHk);
        m.put("totalHousekeepers", totalHk);
        m.put("pendingAudit", pendingAudit);
        m.put("monthOrders", monthOrders);
        m.put("monthAmount", monthAmount.setScale(2, RoundingMode.HALF_UP));
        m.put("inService", inService);
        m.put("pendingDispatch", pending);
        m.put("openComplaints", openComplaints);
        return m;
    }

    /** 看板 7 张图的数据，一次返回，减少首屏请求数 */
    public Map<String, Object> dashboard() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("monthlyOrders", monthlyOrders(6));
        data.put("serviceShare", serviceShare());
        data.put("creditDistribution", creditService.distribution());
        data.put("monthlyAmount", monthlyAmount(6));
        data.put("abnormalTrend", abnormalTrend(4));
        data.put("complaintShare", complaintShare());
        data.put("skillShare", skillShare());
        return data;
    }

    /** 近 N 个月订单量（含本月） */
    public List<Map<String, Object>> monthlyOrders(int months) {
        List<ServiceOrder> all = orderMapper.selectList(null);
        List<Map<String, Object>> list = new ArrayList<>();
        YearMonth now = YearMonth.now();
        for (int i = months - 1; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            int c = 0;
            for (ServiceOrder o : all) {
                if (YearMonth.from(o.getCreateTime()).equals(ym)) {
                    c++;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", ym.getMonthValue() + "月");
            m.put("value", c);
            list.add(m);
        }
        return list;
    }

    /** 近 N 个月完成订单金额 */
    public List<Map<String, Object>> monthlyAmount(int months) {
        List<ServiceOrder> all = orderMapper.selectList(Wrappers.<ServiceOrder>lambdaQuery()
                .eq(ServiceOrder::getStatus, 3));
        List<Map<String, Object>> list = new ArrayList<>();
        YearMonth now = YearMonth.now();
        for (int i = months - 1; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            BigDecimal sum = BigDecimal.ZERO;
            for (ServiceOrder o : all) {
                if (YearMonth.from(o.getAppointDate()).equals(ym)) {
                    sum = sum.add(o.getAmount() == null ? BigDecimal.ZERO : o.getAmount());
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", ym.getMonthValue() + "月");
            m.put("value", sum.setScale(2, RoundingMode.HALF_UP));
            list.add(m);
        }
        return list;
    }

    /** 服务类型订单占比 */
    public List<Map<String, Object>> serviceShare() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (ServiceOrder o : orderMapper.selectList(null)) {
            map.merge(o.getServiceType(), 1, Integer::sum);
        }
        return toShare(map);
    }

    /** 投诉类型占比 */
    public List<Map<String, Object>> complaintShare() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (Complaint c : complaintMapper.selectList(null)) {
            map.merge(c.getType(), 1, Integer::sum);
        }
        return toShare(map);
    }

    /** 阿姨技能分布（一个阿姨可能有多个技能，按技能计数） */
    public List<Map<String, Object>> skillShare() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (Housekeeper h : hkMapper.selectList(null)) {
            if (h.getSkills() == null) {
                continue;
            }
            for (String s : h.getSkills().split(",")) {
                if (!s.isBlank()) {
                    map.merge(s.trim(), 1, Integer::sum);
                }
            }
        }
        List<Map<String, Object>> list = new ArrayList<>();
        map.forEach((k, v) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", k);
            m.put("value", v);
            list.add(m);
        });
        list.sort((a, b) -> Integer.compare((Integer) b.get("value"), (Integer) a.get("value")));
        return list;
    }

    /** 近 N 周打卡异常数 */
    public List<Map<String, Object>> abnormalTrend(int weeks) {
        List<ServiceLog> logs = logMapper.selectList(Wrappers.<ServiceLog>lambdaQuery()
                .eq(ServiceLog::getAbnormal, 1));
        List<Map<String, Object>> list = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = weeks - 1; i >= 0; i--) {
            LocalDate begin = today.minusWeeks(i + 1);
            LocalDate end = today.minusWeeks(i);
            int c = 0;
            for (ServiceLog l : logs) {
                if (l.getCheckIn() == null) {
                    continue;
                }
                LocalDate d = l.getCheckIn().toLocalDate();
                if (!d.isBefore(begin) && d.isBefore(end)) {
                    c++;
                }
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", "第" + (weeks - i) + "周");
            m.put("value", c);
            list.add(m);
        }
        return list;
    }

    /** 订单经营指标：成交率、客单价、投诉率、平均评分 */
    public Map<String, Object> orderStats(String month) {
        List<ServiceOrder> all = orderMapper.selectList(null);
        // 不传月份时默认取「最近有订单数据的月份」，否则月初打开页面全是 0，看不出经营情况
        String m = (month == null || month.length() < 7) ? latestMonth(all) : month.substring(0, 7);
        int total = 0, done = 0, cancelled = 0;
        BigDecimal amount = BigDecimal.ZERO;
        for (ServiceOrder o : all) {
            if (!YearMonth.from(o.getCreateTime()).toString().equals(m)) {
                continue;
            }
            total++;
            if (o.getStatus() != null && o.getStatus() == 3) {
                done++;
                amount = amount.add(o.getAmount() == null ? BigDecimal.ZERO : o.getAmount());
            }
            if (o.getStatus() != null && o.getStatus() == 4) {
                cancelled++;
            }
        }
        // 投诉率必须与成交量同口径：只统计当月新增的投诉，否则会拿全量投诉除以本月订单数得出 1200%
        YearMonth ym = YearMonth.parse(m);
        Long complaints = complaintMapper.selectCount(Wrappers.<Complaint>lambdaQuery()
                .ge(Complaint::getCreateTime, ym.atDay(1).atStartOfDay())
                .lt(Complaint::getCreateTime, ym.plusMonths(1).atDay(1).atStartOfDay()));
        List<Review> reviews = reviewMapper.selectList(null);
        double avgStar = reviews.isEmpty() ? 0 : reviews.stream()
                .mapToInt(r -> r.getStar() == null ? 5 : r.getStar()).average().orElse(0);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("month", m);
        data.put("total", total);
        data.put("done", done);
        data.put("cancelled", cancelled);
        data.put("amount", amount.setScale(2, RoundingMode.HALF_UP));
        data.put("avgPrice", done == 0 ? BigDecimal.ZERO
                : amount.divide(BigDecimal.valueOf(done), 2, RoundingMode.HALF_UP));
        data.put("doneRate", total == 0 ? 0 : Math.round(done * 1000.0 / total) / 10.0);
        data.put("cancelRate", total == 0 ? 0 : Math.round(cancelled * 1000.0 / total) / 10.0);
        data.put("complaintRate", total == 0 ? 0 : Math.round(complaints * 1000.0 / total) / 10.0);
        data.put("avgStar", Math.round(avgStar * 10) / 10.0);
        return data;
    }

    /** 默认统计月份：取最近一个「有完成订单」的月份，月初打开页面才不会全是 0 */
    private String latestMonth(List<ServiceOrder> all) {
        return all.stream()
                .filter(o -> o.getStatus() != null && o.getStatus() == 3 && o.getCreateTime() != null)
                .map(o -> YearMonth.from(o.getCreateTime()))
                .max(Comparator.naturalOrder())
                .or(() -> all.stream()
                        .map(ServiceOrder::getCreateTime)
                        .filter(Objects::nonNull)
                        .map(YearMonth::from)
                        .max(Comparator.naturalOrder()))
                .map(YearMonth::toString)
                .orElse(YearMonth.now().toString());
    }

    /** 可选的结算月份列表 */
    public List<String> months() {
        Set<String> set = new TreeSet<>(Comparator.reverseOrder());
        for (Settlement s : settleMapper.selectList(null)) {
            set.add(s.getMonth());
        }
        YearMonth now = YearMonth.now();
        for (int i = 0; i < 3; i++) {
            set.add(now.minusMonths(i).toString());
        }
        return new ArrayList<>(set);
    }

    private List<Map<String, Object>> toShare(Map<String, Integer> map) {
        int total = map.values().stream().mapToInt(Integer::intValue).sum();
        List<Map<String, Object>> list = new ArrayList<>();
        map.forEach((k, v) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", k);
            m.put("value", v);
            m.put("percent", total == 0 ? 0 : Math.round(v * 1000.0 / total) / 10.0);
            list.add(m);
        });
        list.sort((a, b) -> Integer.compare((Integer) b.get("value"), (Integer) a.get("value")));
        return list;
    }
}
