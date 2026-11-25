package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.ChangeRequest;
import com.housekeeping.entity.Housekeeper;
import com.housekeeping.entity.ServiceOrder;
import com.housekeeping.entity.SysUser;
import com.housekeeping.mapper.ChangeRequestMapper;
import com.housekeeping.mapper.HousekeeperMapper;
import com.housekeeping.mapper.ServiceOrderMapper;
import com.housekeeping.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 换人申请：客户对服务不满意可申请换人，派单员处理并记录原因（需求 3.1）。
 * 处理通过时同步更换订单阿姨、释放原阿姨档期并把新阿姨置为已派单。
 */
@Service
public class ChangeService {

    private final ChangeRequestMapper changeMapper;
    private final ServiceOrderMapper orderMapper;
    private final HousekeeperMapper hkMapper;
    private final SysUserMapper userMapper;

    public ChangeService(ChangeRequestMapper changeMapper, ServiceOrderMapper orderMapper,
                         HousekeeperMapper hkMapper, SysUserMapper userMapper) {
        this.changeMapper = changeMapper;
        this.orderMapper = orderMapper;
        this.hkMapper = hkMapper;
        this.userMapper = userMapper;
    }

    public PageResult<Map<String, Object>> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        Integer status = ParamUtil.intVal(q.get("status"));

        LambdaQueryWrapper<ChangeRequest> w = Wrappers.lambdaQuery();
        if ("customer".equals(UserContext.roleCode())) {
            w.eq(ChangeRequest::getCustomerId, UserContext.userId());
        }
        if (status != null) {
            w.eq(ChangeRequest::getStatus, status);
        }
        w.orderByAsc(ChangeRequest::getStatus).orderByDesc(ChangeRequest::getCreateTime);
        Page<ChangeRequest> p = changeMapper.selectPage(new Page<>(page, size), w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (ChangeRequest c : p.getRecords()) {
            rows.add(toVo(c));
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    /** 客户提交换人申请：同一订单不能有两条未结案的申请 */
    public Long submit(Map<String, Object> body) {
        Long orderId = ParamUtil.longVal(body.get("orderId"));
        String reason = ParamUtil.str(body.get("reason"));
        if (orderId == null) {
            throw new BizException(400, "请选择订单");
        }
        if (reason == null || reason.length() < 5) {
            throw new BizException(400, "请说明换人原因（至少 5 个字）");
        }
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!o.getCustomerId().equals(UserContext.userId())) {
            throw new BizException(403, "只能对自己的订单申请换人");
        }
        if (o.getStatus() != 1 && o.getStatus() != 2) {
            throw new BizException(400, "只有已派单或服务中的订单可以换人");
        }
        Long dup = changeMapper.selectCount(Wrappers.<ChangeRequest>lambdaQuery()
                .eq(ChangeRequest::getOrderId, orderId).in(ChangeRequest::getStatus, 0, 1));
        if (dup != null && dup > 0) {
            throw new BizException(400, "该订单已有待处理的换人申请");
        }
        ChangeRequest c = new ChangeRequest();
        c.setOrderId(orderId);
        c.setCustomerId(UserContext.userId());
        c.setHousekeeperId(o.getHousekeeperId());
        c.setReason(reason);
        c.setStatus(0);
        c.setCreateTime(LocalDateTime.now());
        changeMapper.insert(c);
        return c.getId();
    }

    /** 处理换人：pass=true 必须指定新阿姨（信用分达标），pass=false 只写驳回 */
    @Transactional
    public void handle(Long id, Boolean pass, Long newHousekeeperId, String remark) {
        ChangeRequest c = changeMapper.selectById(id);
        if (c == null) {
            throw new BizException(404, "换人申请不存在");
        }
        if (c.getStatus() != 0 && c.getStatus() != 1) {
            throw new BizException(400, "该申请已结案");
        }
        ServiceOrder o = orderMapper.selectById(c.getOrderId());
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (Boolean.TRUE.equals(pass)) {
            if (newHousekeeperId == null) {
                throw new BizException(400, "请选择替换的阿姨");
            }
            Housekeeper nh = hkMapper.selectById(newHousekeeperId);
            if (nh == null) {
                throw new BizException(404, "新阿姨档案不存在");
            }
            if (nh.getCreditScore() == null || nh.getCreditScore() < 60) {
                throw new BizException(400, nh.getName() + " 信用分低于 60 分，不能派单");
            }
            o.setHousekeeperId(newHousekeeperId);
            o.setDispatchType(2);
            o.setDispatchRemark("换人：" + (remark == null ? c.getReason() : remark));
            o.setUpdateTime(LocalDateTime.now());
            orderMapper.updateById(o);
            c.setStatus(2);
            c.setNewHousekeeperId(newHousekeeperId);
        } else {
            c.setStatus(3);
        }
        c.setHandleBy(UserContext.userId());
        c.setHandleTime(LocalDateTime.now());
        if (remark != null && !remark.isBlank()) {
            c.setReason(c.getReason() + "｜处理意见：" + remark);
        }
        changeMapper.updateById(c);
    }

    private Map<String, Object> toVo(ChangeRequest c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("orderId", c.getOrderId());
        ServiceOrder o = orderMapper.selectById(c.getOrderId());
        m.put("orderNo", o == null ? "" : o.getOrderNo());
        m.put("serviceType", o == null ? "" : o.getServiceType());
        SysUser cu = userMapper.selectById(c.getCustomerId());
        m.put("customerName", cu == null ? "" : cu.getRealName());
        Housekeeper h = hkMapper.selectById(c.getHousekeeperId());
        m.put("housekeeperName", h == null ? "" : h.getName());
        m.put("newHousekeeperId", c.getNewHousekeeperId());
        if (c.getNewHousekeeperId() != null) {
            Housekeeper nh = hkMapper.selectById(c.getNewHousekeeperId());
            m.put("newHousekeeperName", nh == null ? "" : nh.getName());
        }
        m.put("reason", c.getReason());
        m.put("status", c.getStatus());
        m.put("handleTime", c.getHandleTime());
        m.put("createTime", c.getCreateTime());
        return m;
    }
}
