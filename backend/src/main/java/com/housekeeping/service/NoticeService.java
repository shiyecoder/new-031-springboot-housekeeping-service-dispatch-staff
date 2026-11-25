package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.SysNotice;
import com.housekeeping.mapper.SysNoticeMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 公告：后台按角色定向发布，各端首页读取「已发布且与自己角色相关」的公告。
 */
@Service
public class NoticeService {

    private final SysNoticeMapper noticeMapper;

    public NoticeService(SysNoticeMapper noticeMapper) {
        this.noticeMapper = noticeMapper;
    }

    public PageResult<SysNotice> list(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        Integer status = ParamUtil.intVal(q.get("status"));
        String keyword = ParamUtil.str(q.get("keyword"));

        LambdaQueryWrapper<SysNotice> w = Wrappers.lambdaQuery();
        String role = UserContext.roleCode();
        // 非管理端只看已发布、且面向自己或全体的公告
        if (!"admin".equals(role) && !"dispatcher".equals(role)) {
            w.eq(SysNotice::getPublishStatus, 1)
                    .and(x -> x.isNull(SysNotice::getTargetRole).or().eq(SysNotice::getTargetRole, role));
        } else if (status != null) {
            w.eq(SysNotice::getPublishStatus, status);
        }
        if (keyword != null && !keyword.isEmpty()) {
            w.like(SysNotice::getTitle, keyword);
        }
        w.orderByDesc(SysNotice::getCreateTime);
        Page<SysNotice> p = noticeMapper.selectPage(new Page<>(page, size), w);
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    /** 保存公告：id 为空是新建，草稿状态 */
    public Long save(Map<String, Object> body) {
        Long id = ParamUtil.longVal(body.get("id"));
        String title = ParamUtil.str(body.get("title"));
        String content = ParamUtil.str(body.get("content"));
        if (title == null || title.isEmpty()) {
            throw new BizException(400, "请填写公告标题");
        }
        if (content == null || content.length() < 10) {
            throw new BizException(400, "公告正文至少 10 个字");
        }
        SysNotice n = id == null ? new SysNotice() : noticeMapper.selectById(id);
        if (n == null) {
            throw new BizException(404, "公告不存在");
        }
        n.setTitle(title);
        n.setContent(content);
        n.setCover(ParamUtil.str(body.get("cover")));
        n.setTargetRole(ParamUtil.str(body.get("targetRole")));
        if (id == null) {
            n.setPublishStatus(0);
            n.setCreateBy(UserContext.userId());
            n.setCreateTime(LocalDateTime.now());
            noticeMapper.insert(n);
        } else {
            noticeMapper.updateById(n);
        }
        return n.getId();
    }

    /** 发布 / 下线：1 发布、2 下线；发布时写 publishAt */
    public void publish(Long id, Integer status) {
        SysNotice n = noticeMapper.selectById(id);
        if (n == null) {
            throw new BizException(404, "公告不存在");
        }
        if (status == null || (status != 1 && status != 2)) {
            throw new BizException(400, "状态只能是发布或下线");
        }
        n.setPublishStatus(status);
        if (status == 1) {
            n.setPublishAt(LocalDateTime.now());
        }
        noticeMapper.updateById(n);
    }

    /** 首页公告条：取最新 3 条已发布公告 */
    public java.util.List<SysNotice> latest() {
        String role = UserContext.getOrNull() == null ? null : UserContext.roleCode();
        return noticeMapper.selectList(Wrappers.<SysNotice>lambdaQuery()
                .eq(SysNotice::getPublishStatus, 1)
                .and(role != null, x -> x.isNull(SysNotice::getTargetRole).or().eq(SysNotice::getTargetRole, role))
                .orderByDesc(SysNotice::getPublishAt)
                .last("limit 3"));
    }
}
