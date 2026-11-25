package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.CreditAppeal;
import com.housekeeping.entity.CreditRecord;
import com.housekeeping.entity.Housekeeper;
import com.housekeeping.mapper.CreditAppealMapper;
import com.housekeeping.mapper.CreditRecordMapper;
import com.housekeeping.mapper.HousekeeperMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 信用体系：加分/扣分留痕、低于阈值自动暂停派单、扣分申诉与复核。
 * 分值规则来自配置（默认 好评 +2 / 差评 -5 / 投诉 -10 / 爽约 -15），需求 3.3。
 */
@Service
public class CreditService {

    private final CreditRecordMapper recordMapper;
    private final CreditAppealMapper appealMapper;
    private final HousekeeperMapper hkMapper;

    @Value("${app.credit.suspend-threshold:60}")
    private int threshold;

    public CreditService(CreditRecordMapper recordMapper, CreditAppealMapper appealMapper,
                         HousekeeperMapper hkMapper) {
        this.recordMapper = recordMapper;
        this.appealMapper = appealMapper;
        this.hkMapper = hkMapper;
    }

    /** 信用流水分页：后台可按阿姨、类型筛选；阿姨端自动限定本人 */
    public PageResult<Map<String, Object>> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        Long hkId = ParamUtil.longVal(q.get("housekeeperId"));
        Integer type = ParamUtil.intVal(q.get("type"));

        if ("housekeeper".equals(UserContext.roleCode())) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            hkId = me == null ? -1L : me.getId();
        }
        LambdaQueryWrapper<CreditRecord> w = Wrappers.lambdaQuery();
        if (hkId != null) {
            w.eq(CreditRecord::getHousekeeperId, hkId);
        }
        if (type != null) {
            w.eq(CreditRecord::getType, type);
        }
        w.orderByDesc(CreditRecord::getCreateTime).orderByDesc(CreditRecord::getId);

        Page<CreditRecord> p = recordMapper.selectPage(new Page<>(page, size), w);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (CreditRecord r : p.getRecords()) {
            Housekeeper h = hkMapper.selectById(r.getHousekeeperId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("housekeeperId", r.getHousekeeperId());
            m.put("housekeeperName", h == null ? "" : h.getName());
            m.put("type", r.getType());
            m.put("scoreChange", r.getScoreChange());
            m.put("reason", r.getReason());
            m.put("scoreAfter", r.getScoreAfter());
            m.put("orderId", r.getOrderId());
            m.put("createTime", r.getCreateTime());
            m.put("appealed", appealMapper.selectCount(Wrappers.<CreditAppeal>lambdaQuery()
                    .eq(CreditAppeal::getCreditRecordId, r.getId())) > 0);
            rows.add(m);
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    /**
     * 写一条信用变动并同步档案分值。
     * 变动后低于阈值 → 档案状态置 3（暂停派单）；恢复派单需人工或申诉通过。
     */
    @Transactional
    public Map<String, Object> apply(Long housekeeperId, int type, int change, String reason, Long orderId) {
        Housekeeper h = hkMapper.selectById(housekeeperId);
        if (h == null) {
            throw new BizException(404, "阿姨档案不存在");
        }
        int before = h.getCreditScore() == null ? 100 : h.getCreditScore();
        int after = Math.max(0, Math.min(100, before + change));

        CreditRecord r = new CreditRecord();
        r.setHousekeeperId(housekeeperId);
        r.setType(type);
        r.setScoreChange(change);
        r.setReason(reason);
        r.setScoreAfter(after);
        r.setOrderId(orderId);
        r.setCreateTime(LocalDateTime.now());
        recordMapper.insert(r);

        Housekeeper upd = new Housekeeper();
        upd.setId(housekeeperId);
        upd.setCreditScore(after);
        if (after < threshold) {
            upd.setStatus(3);
        }
        hkMapper.updateById(upd);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("recordId", r.getId());
        data.put("before", before);
        data.put("after", after);
        data.put("suspended", after < threshold);
        return data;
    }

    /** 后台手工调整（好评/差评/投诉/爽约），change 由 type 决定，避免前端随意填分值 */
    public Map<String, Object> adjust(Map<String, Object> body) {
        Long hkId = ParamUtil.longVal(body.get("housekeeperId"));
        Integer type = ParamUtil.intVal(body.get("type"));
        String reason = ParamUtil.str(body.get("reason"));
        if (hkId == null || type == null) {
            throw new BizException(400, "请选择阿姨与变动类型");
        }
        if (reason == null || reason.isBlank()) {
            throw new BizException(400, "请填写变动原因");
        }
        int change = switch (type) {
            case 1 -> 2;
            case 2 -> -5;
            case 3 -> -10;
            case 4 -> -15;
            default -> throw new BizException(400, "不支持的变动类型");
        };
        return apply(hkId, type, change, reason, ParamUtil.longVal(body.get("orderId")));
    }

    /** 阿姨提交申诉：一条扣分记录只能申诉一次 */
    public Long submitAppeal(Map<String, Object> body) {
        Long recordId = ParamUtil.longVal(body.get("creditRecordId"));
        String reason = ParamUtil.str(body.get("reason"));
        if (recordId == null || reason == null || reason.length() < 5) {
            throw new BizException(400, "请填写至少 5 个字的申诉理由");
        }
        CreditRecord r = recordMapper.selectById(recordId);
        if (r == null) {
            throw new BizException(404, "扣分记录不存在");
        }
        if (r.getScoreChange() != null && r.getScoreChange() > 0) {
            throw new BizException(400, "只有扣分记录可以申诉");
        }
        Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
        if (me != null && !me.getId().equals(r.getHousekeeperId())) {
            throw new BizException(403, "只能对自己名下的扣分提交申诉");
        }
        Long dup = appealMapper.selectCount(Wrappers.<CreditAppeal>lambdaQuery()
                .eq(CreditAppeal::getCreditRecordId, recordId));
        if (dup != null && dup > 0) {
            throw new BizException(400, "该扣分已提交过申诉");
        }
        CreditAppeal a = new CreditAppeal();
        a.setCreditRecordId(recordId);
        a.setHousekeeperId(r.getHousekeeperId());
        a.setReason(reason);
        a.setStatus(0);
        a.setApplyTime(LocalDateTime.now());
        appealMapper.insert(a);
        return a.getId();
    }

    public PageResult<Map<String, Object>> appealList(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        Integer status = ParamUtil.intVal(q.get("status"));
        Long hkId = ParamUtil.longVal(q.get("housekeeperId"));
        if ("housekeeper".equals(UserContext.roleCode())) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            hkId = me == null ? -1L : me.getId();
        }
        LambdaQueryWrapper<CreditAppeal> w = Wrappers.lambdaQuery();
        if (status != null) {
            w.eq(CreditAppeal::getStatus, status);
        }
        if (hkId != null) {
            w.eq(CreditAppeal::getHousekeeperId, hkId);
        }
        w.orderByAsc(CreditAppeal::getStatus).orderByDesc(CreditAppeal::getApplyTime);
        Page<CreditAppeal> p = appealMapper.selectPage(new Page<>(page, size), w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (CreditAppeal a : p.getRecords()) {
            Housekeeper h = hkMapper.selectById(a.getHousekeeperId());
            CreditRecord r = recordMapper.selectById(a.getCreditRecordId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("housekeeperId", a.getHousekeeperId());
            m.put("housekeeperName", h == null ? "" : h.getName());
            m.put("creditRecordId", a.getCreditRecordId());
            m.put("scoreChange", r == null ? null : r.getScoreChange());
            m.put("recordReason", r == null ? "" : r.getReason());
            m.put("reason", a.getReason());
            m.put("status", a.getStatus());
            m.put("reply", a.getReply());
            m.put("applyTime", a.getApplyTime());
            m.put("handleTime", a.getHandleTime());
            rows.add(m);
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    /** 复核申诉：通过则把扣掉的分补回去（type=5 申诉恢复），驳回只写意见 */
    @Transactional
    public void handleAppeal(Long id, Boolean pass, String reply) {
        CreditAppeal a = appealMapper.selectById(id);
        if (a == null) {
            throw new BizException(404, "申诉不存在");
        }
        if (a.getStatus() != 0) {
            throw new BizException(400, "该申诉已处理");
        }
        a.setStatus(Boolean.TRUE.equals(pass) ? 1 : 2);
        a.setReply(reply);
        a.setHandlerId(UserContext.userId());
        a.setHandleTime(LocalDateTime.now());
        appealMapper.updateById(a);

        if (Boolean.TRUE.equals(pass)) {
            CreditRecord r = recordMapper.selectById(a.getCreditRecordId());
            if (r != null && r.getScoreChange() != null && r.getScoreChange() < 0) {
                apply(a.getHousekeeperId(), 5, -r.getScoreChange(),
                        "申诉通过，恢复扣分：" + r.getReason(), r.getOrderId());
            }
        }
    }

    /** 信用分分布（看板用）：<60 / 60-69 / 70-79 / 80-89 / 90+ */
    public List<Map<String, Object>> distribution() {
        List<Housekeeper> all = hkMapper.selectList(null);
        int[] buckets = new int[5];
        for (Housekeeper h : all) {
            int c = h.getCreditScore() == null ? 0 : h.getCreditScore();
            if (c < 60) {
                buckets[0]++;
            } else if (c < 70) {
                buckets[1]++;
            } else if (c < 80) {
                buckets[2]++;
            } else if (c < 90) {
                buckets[3]++;
            } else {
                buckets[4]++;
            }
        }
        String[] labels = {"<60", "60-69", "70-79", "80-89", "90+"};
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", labels[i]);
            m.put("value", buckets[i]);
            list.add(m);
        }
        return list;
    }
}
