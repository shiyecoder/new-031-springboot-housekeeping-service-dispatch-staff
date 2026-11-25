package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.Housekeeper;
import com.housekeeping.entity.Review;
import com.housekeeping.entity.ServiceOrder;
import com.housekeeping.entity.SysUser;
import com.housekeeping.mapper.HousekeeperMapper;
import com.housekeeping.mapper.ReviewMapper;
import com.housekeeping.mapper.ServiceOrderMapper;
import com.housekeeping.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 服务评价：客户对已完成订单评分，好评/差评直接触发信用分变动（需求 3.3）。
 */
@Service
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final ServiceOrderMapper orderMapper;
    private final HousekeeperMapper hkMapper;
    private final SysUserMapper userMapper;
    private final CreditService creditService;

    public ReviewService(ReviewMapper reviewMapper, ServiceOrderMapper orderMapper,
                         HousekeeperMapper hkMapper, SysUserMapper userMapper, CreditService creditService) {
        this.reviewMapper = reviewMapper;
        this.orderMapper = orderMapper;
        this.hkMapper = hkMapper;
        this.userMapper = userMapper;
        this.creditService = creditService;
    }

    public PageResult<Map<String, Object>> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        Long hkId = ParamUtil.longVal(q.get("housekeeperId"));
        Integer star = ParamUtil.intVal(q.get("star"));
        String keyword = ParamUtil.str(q.get("keyword"));

        if ("housekeeper".equals(UserContext.roleCode())) {
            Housekeeper me = hkMapper.selectOne(Wrappers.<Housekeeper>lambdaQuery()
                    .eq(Housekeeper::getUserId, UserContext.userId()).last("limit 1"));
            hkId = me == null ? -1L : me.getId();
        }
        LambdaQueryWrapper<Review> w = Wrappers.lambdaQuery();
        if (hkId != null) {
            w.eq(Review::getHousekeeperId, hkId);
        }
        if (star != null) {
            w.eq(Review::getStar, star);
        }
        if ("customer".equals(UserContext.roleCode())) {
            w.eq(Review::getCustomerId, UserContext.userId());
        }
        if (keyword != null && !keyword.isEmpty()) {
            w.like(Review::getContent, keyword);
        }
        w.orderByDesc(Review::getCreateTime).orderByDesc(Review::getId);
        Page<Review> p = reviewMapper.selectPage(new Page<>(page, size), w);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Review r : p.getRecords()) {
            rows.add(toVo(r));
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    /** 提交评价：必须是自己名下且已完成的订单，一单一评 */
    @Transactional
    public Long submit(Map<String, Object> body) {
        Long orderId = ParamUtil.longVal(body.get("orderId"));
        Integer star = ParamUtil.intVal(body.get("star"));
        String content = ParamUtil.str(body.get("content"));
        if (orderId == null || star == null || star < 1 || star > 5) {
            throw new BizException(400, "请选择 1-5 星评分");
        }
        ServiceOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(404, "订单不存在");
        }
        if (!o.getCustomerId().equals(UserContext.userId())) {
            throw new BizException(403, "只能评价自己的订单");
        }
        if (o.getStatus() != 3) {
            throw new BizException(400, "服务完成后才能评价");
        }
        Long dup = reviewMapper.selectCount(Wrappers.<Review>lambdaQuery().eq(Review::getOrderId, orderId));
        if (dup != null && dup > 0) {
            throw new BizException(400, "该订单已评价");
        }
        Review r = new Review();
        r.setOrderId(orderId);
        r.setCustomerId(UserContext.userId());
        r.setHousekeeperId(o.getHousekeeperId());
        r.setStar(star);
        r.setContent(content);
        r.setTags(ParamUtil.str(body.get("tags")));
        r.setCreateTime(LocalDateTime.now());
        reviewMapper.insert(r);

        // 好评 +2 / 差评 -5（需求 3.3 评分规则）
        if (o.getHousekeeperId() != null) {
            if (star >= 4) {
                creditService.apply(o.getHousekeeperId(), 1, 2,
                        o.getOrderNo() + " 客户 " + star + " 星好评", o.getId());
            } else if (star <= 3) {
                creditService.apply(o.getHousekeeperId(), 2, -5,
                        o.getOrderNo() + " 客户 " + star + " 星评价", o.getId());
            }
        }
        return r.getId();
    }

    /** 星级分布与平均分（看板与评价页头部使用） */
    public Map<String, Object> distribution() {
        List<Review> all = reviewMapper.selectList(null);
        int[] count = new int[6];
        double sum = 0;
        for (Review r : all) {
            int s = r.getStar() == null ? 5 : r.getStar();
            count[s]++;
            sum += s;
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", i + " 星");
            m.put("value", count[i]);
            rows.add(m);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", all.size());
        data.put("avg", all.isEmpty() ? 0 : Math.round(sum / all.size() * 10) / 10.0);
        data.put("rows", rows);
        return data;
    }

    private Map<String, Object> toVo(Review r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("orderId", r.getOrderId());
        ServiceOrder o = orderMapper.selectById(r.getOrderId());
        m.put("orderNo", o == null ? "" : o.getOrderNo());
        m.put("serviceType", o == null ? "" : o.getServiceType());
        SysUser c = userMapper.selectById(r.getCustomerId());
        m.put("customerName", c == null ? "" : c.getRealName());
        Housekeeper h = hkMapper.selectById(r.getHousekeeperId());
        m.put("housekeeperName", h == null ? "" : h.getName());
        m.put("housekeeperId", r.getHousekeeperId());
        m.put("star", r.getStar());
        m.put("content", r.getContent());
        m.put("tags", r.getTags());
        m.put("createTime", r.getCreateTime());
        return m;
    }
}
