package com.housekeeping.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.housekeeping.common.BizException;
import com.housekeeping.common.GeoUtil;
import com.housekeeping.entity.Housekeeper;
import com.housekeeping.entity.HousekeeperSlot;
import com.housekeeping.entity.ServiceOrder;
import com.housekeeping.mapper.HousekeeperMapper;
import com.housekeeping.mapper.HousekeeperSlotMapper;
import com.housekeeping.mapper.ServiceOrderMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 智能派单匹配。
 * 排序权重（需求 3.1）：技能匹配 40% + 档期可用 30% + 距离 20% + 信用分 10%。
 * 信用分低于阈值的阿姨不进入推荐列表（需求 3.4 第 1 条）。
 */
@Service
public class DispatchService {

    private final HousekeeperMapper hkMapper;
    private final HousekeeperSlotMapper slotMapper;
    private final ServiceOrderMapper orderMapper;
    private final ComplaintService complaintService;

    @Value("${app.credit.suspend-threshold:60}")
    private int suspendThreshold;

    public DispatchService(HousekeeperMapper hkMapper, HousekeeperSlotMapper slotMapper,
                           ServiceOrderMapper orderMapper, ComplaintService complaintService) {
        this.hkMapper = hkMapper;
        this.slotMapper = slotMapper;
        this.orderMapper = orderMapper;
        this.complaintService = complaintService;
    }

    /**
     * 匹配阿姨：serviceType 必填，date 缺省今天，address 用于算距离。
     * 返回按匹配度倒序的候选，附带可占用的空闲档期（无空闲档期的候选排最后并标记）。
     */
    public List<Map<String, Object>> match(String serviceType, LocalDate date, String address, Integer duration) {
        if (serviceType == null || serviceType.isBlank()) {
            throw new BizException(400, "请先选择服务类型");
        }
        LocalDate day = date == null ? LocalDate.now() : date;
        int hours = duration == null || duration <= 0 ? 4 : duration;
        LocalTime needStart = LocalTime.of(8, 0);
        LocalTime needEnd = needStart.plusHours(Math.min(hours, 12));

        double[] target = GeoUtil.resolve(address);

        List<Housekeeper> all = hkMapper.selectList(Wrappers.<Housekeeper>lambdaQuery()
                .eq(Housekeeper::getStatus, 1)
                .ge(Housekeeper::getCreditScore, suspendThreshold)
                .orderByDesc(Housekeeper::getCreditScore));
        if (all.isEmpty()) {
            return Collections.emptyList();
        }

        // 一次性取出当天空闲档期，避免逐个查询
        List<HousekeeperSlot> freeSlots = slotMapper.selectList(Wrappers.<HousekeeperSlot>lambdaQuery()
                .eq(HousekeeperSlot::getWorkDate, day)
                .eq(HousekeeperSlot::getStatus, 0)
                .orderByAsc(HousekeeperSlot::getStartTime));
        Map<Long, List<HousekeeperSlot>> slotMap = freeSlots.stream()
                .collect(Collectors.groupingBy(HousekeeperSlot::getHousekeeperId));

        List<Map<String, Object>> result = new ArrayList<>();
        // 有未处理投诉的阿姨暂停接新单（需求 3.4 第 4 条）
        Set<Long> blocked = complaintService.housekeepersWithOpenComplaint();
        for (Housekeeper h : all) {
            if (blocked.contains(h.getId())) {
                continue;
            }
            double skillFit = h.getSkills() != null && h.getSkills().contains(serviceType) ? 1.0 : 0.25;
            List<HousekeeperSlot> slots = slotMap.getOrDefault(h.getId(), Collections.emptyList());
            HousekeeperSlot usable = null;
            for (HousekeeperSlot s : slots) {
                // 档期需覆盖需求时段（默认 08:00 起、按时长推算结束时刻）
                if (!s.getStartTime().isAfter(needStart) && !s.getEndTime().isBefore(needEnd)) {
                    usable = s;
                    break;
                }
            }
            double slotFit = usable == null ? 0 : 1.0;
            int distM = GeoUtil.distanceMeters(h.getLat() == null ? 30.2741 : h.getLat().doubleValue(),
                    h.getLng() == null ? 120.1551 : h.getLng().doubleValue(), target[0], target[1]);
            double distFit = Math.max(0, 1 - Math.min(distM / 1000.0, 20) / 20);

            // 同一阿姨同一时段只能有一个服务中订单（需求 3.4 第 2 条）
            Long busy = orderMapper.selectCount(Wrappers.<ServiceOrder>lambdaQuery()
                    .eq(ServiceOrder::getHousekeeperId, h.getId())
                    .eq(ServiceOrder::getStatus, 2));
            boolean onService = busy != null && busy > 0;

            double score = skillFit * 40 + slotFit * 30 + distFit * 20
                    + (h.getCreditScore() == null ? 0 : h.getCreditScore() / 100.0 * 10);
            if (onService) {
                score -= 25;
            }

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("housekeeperId", h.getId());
            m.put("name", h.getName());
            m.put("phone", h.getPhone());
            m.put("photo", h.getPhoto());
            m.put("skills", h.getSkills());
            m.put("experienceYears", h.getExperienceYears());
            m.put("creditScore", h.getCreditScore());
            m.put("serviceArea", h.getServiceArea());
            m.put("distanceMeters", distM);
            m.put("distanceKm", BigDecimal.valueOf(distM / 1000.0).setScale(1, java.math.RoundingMode.HALF_UP));
            m.put("matchScore", (int) Math.round(score));
            m.put("skillFit", (int) Math.round(skillFit * 100));
            m.put("slotId", usable == null ? null : usable.getId());
            m.put("slotText", usable == null ? "当日无空闲档期"
                    : usable.getStartTime() + " - " + usable.getEndTime());
            m.put("available", usable != null && !onService);
            m.put("onService", onService);
            result.add(m);
        }
        result.sort((a, b) -> Integer.compare((Integer) b.get("matchScore"), (Integer) a.get("matchScore")));
        return result.size() > 10 ? result.subList(0, 10) : result;
    }
}
