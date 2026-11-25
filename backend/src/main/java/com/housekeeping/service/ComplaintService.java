package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.*;
import com.housekeeping.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 投诉工单：客户提交 → 派单员/管理员处理 → 关闭时按类型扣信用分。
 * 需求 3.4 第 4 条：投诉未处理完成前该阿姨暂停接新单（匹配与派单时排除）。
 */
@Service
public class ComplaintService {

    private final ComplaintMapper complaintMapper;
    private final ServiceOrderMapper orderMapper;
    private final HousekeeperMapper hkMapper;
    private final SysUserMapper userMapper;
    private final CreditService creditService;

    public ComplaintService(ComplaintMapper complaintMapper, ServiceOrderMapper orderMapper,
                            HousekeeperMapper hkMapper, SysUserMapper userMapper, CreditService creditService) {
        this.complaintMapper = complaintMapper;
        this.orderMapper = orderMapper;
        this.hkMapper = hkMapper;
        this.userMapper = userMapper;
        this.creditService = creditService;
    }

    public PageResult<Map<String, Object>> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        Integer status = ParamUtil.intVal(q.get("status"));
        String keyword = ParamUtil.str(q.get("keyword"));

        LambdaQueryWrapper<Complaint> w = Wrappers.lambdaQuery();
        if ("customer".equals(UserContext.roleCode())) {
            w.eq(Complaint::getCustomerId, UserContext.userId());
        }
        if ("housekeeper".equals(UserContext.roleCode())) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            w.eq(Complaint::getHousekeeperId, me == null ? -1L : me.getId());
        }
        if (status != null) {
            w.eq(Complaint::getStatus, status);
        }
        if (keyword != null && !keyword.isEmpty()) {
            w.and(x -> x.like(Complaint::getContent, keyword).or().like(Complaint::getType, keyword));
        }
        w.orderByAsc(Complaint::getStatus).orderByDesc(Complaint::getCreateTime);
        Page<Complaint> p = complaintMapper.selectPage(new Page<>(page, size), w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Complaint c : p.getRecords()) {
            rows.add(toVo(c));
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    /** 客户提交投诉：只能投诉自己已完成的订单，同一订单不可重复投诉 */
    public Long submit(Map<String, Object> body) {
        Long orderId = ParamUtil.longVal(body.get("orderId"));
        String type = ParamUtil.str(body.get("type"));
        String content = ParamUtil.str(body.get("content"));
        if (orderId == null) {
            throw new BizException(400, "请选择要投诉的订单");
        }
        if (content == null || content.length() < 5) {
            throw new BizException(400, "请描述具体问题（至少 5 个字）");
        }
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!o.getCustomerId().equals(UserContext.userId())) {
            throw new BizException(403, "只能投诉自己的订单");
        }
        if (o.getStatus() != 3) {
            throw new BizException(400, "服务完成后才能投诉");
        }
        Long dup = complaintMapper.selectCount(Wrappers.<Complaint>lambdaQuery()
                .eq(Complaint::getOrderId, orderId).ne(Complaint::getStatus, 2));
        if (dup != null && dup > 0) {
            throw new BizException(400, "该订单已有未关闭的投诉");
        }
        Complaint c = new Complaint();
        c.setOrderId(orderId);
        c.setCustomerId(UserContext.userId());
        c.setHousekeeperId(o.getHousekeeperId());
        c.setType(type == null ? "其他" : type);
        c.setContent(content);
        c.setStatus(0);
        c.setCreateTime(LocalDateTime.now());
        complaintMapper.insert(c);
        return c.getId();
    }

    /** 处理投诉：转处理中只记录，关闭时按类型扣分（其他类不扣分） */
    @Transactional
    public void handle(Long id, Integer status, String result) {
        Complaint c = complaintMapper.selectById(id);
        if (c == null) {
            throw new BizException(404, "投诉不存在");
        }
        if (c.getStatus() != null && c.getStatus() == 2) {
            throw new BizException(400, "该投诉已关闭");
        }
        if (status == null || status < 1 || status > 2) {
            throw new BizException(400, "处理结果只能是「处理中」或「已关闭」");
        }
        if (status == 2 && (result == null || result.isBlank())) {
            throw new BizException(400, "关闭投诉需填写处理结果");
        }
        c.setStatus(status);
        if (result != null) {
            c.setResult(result);
        }
        c.setHandleBy(UserContext.userId());
        c.setHandleTime(LocalDateTime.now());
        complaintMapper.updateById(c);

        // 关闭且类型成立 → 扣 10 分；用结果前缀标记避免重复扣分
        if (status == 2 && c.getHousekeeperId() != null && !"其他".equals(c.getType())) {
            boolean already = c.getResult() != null && c.getResult().startsWith("[已扣分]");
            if (!already) {
                creditService.apply(c.getHousekeeperId(), 3, -10,
                        "投诉核实成立（" + c.getType() + "）", c.getOrderId());
                c.setResult("[已扣分] " + c.getResult());
                complaintMapper.updateById(c);
            }
        }
    }

    /** 待处理投诉的阿姨 ID 集合：匹配与派单时排除（需求 3.4 第 4 条） */
    public Set<Long> housekeepersWithOpenComplaint() {
        List<Complaint> list = complaintMapper.selectList(Wrappers.<Complaint>lambdaQuery()
                .in(Complaint::getStatus, 0, 1));
        Set<Long> ids = new HashSet<>();
        for (Complaint c : list) {
            if (c.getHousekeeperId() != null) {
                ids.add(c.getHousekeeperId());
            }
        }
        return ids;
    }

    private Map<String, Object> toVo(Complaint c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("orderId", c.getOrderId());
        ServiceOrder o = orderMapper.selectById(c.getOrderId());
        m.put("orderNo", o == null ? "" : o.getOrderNo());
        m.put("type", c.getType());
        m.put("content", c.getContent());
        SysUser cu = userMapper.selectById(c.getCustomerId());
        m.put("customerName", cu == null ? "" : cu.getRealName());
        m.put("customerPhone", cu == null ? "" : cu.getPhone());
        Housekeeper h = hkMapper.selectById(c.getHousekeeperId());
        m.put("housekeeperName", h == null ? "" : h.getName());
        m.put("housekeeperId", c.getHousekeeperId());
        m.put("status", c.getStatus());
        // 库里用 [已扣分] 前缀做「只扣一次」的幂等标记，返回给前端时去掉，别让内部标记露到页面上
        String result = c.getResult();
        if (result != null && result.startsWith("[已扣分]")) {
            result = result.substring("[已扣分]".length()).trim();
        }
        m.put("result", result);
        m.put("handleTime", c.getHandleTime());
        m.put("createTime", c.getCreateTime());
        return m;
    }
}
