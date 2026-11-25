package com.housekeeping.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.housekeeping.common.BizException;
import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.entity.*;
import com.housekeeping.mapper.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 系统管理：账号、角色、菜单分配、操作日志、价格体系。
 * 菜单管理本身是隐藏项（assignable=0），分配菜单时不出现（需求第 12 条）。
 */
@Service
public class SystemService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysOperationLogMapper logMapper;
    private final PriceRuleMapper priceMapper;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public SystemService(SysUserMapper userMapper, SysRoleMapper roleMapper, SysMenuMapper menuMapper,
                         SysRoleMenuMapper roleMenuMapper, SysOperationLogMapper logMapper,
                         PriceRuleMapper priceMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.logMapper = logMapper;
        this.priceMapper = priceMapper;
    }

    public PageResult<Map<String, Object>> users(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        String keyword = ParamUtil.str(q.get("keyword"));
        String role = ParamUtil.str(q.get("roleCode"));

        LambdaQueryWrapper<SysUser> w = Wrappers.lambdaQuery();
        if (keyword != null && !keyword.isEmpty()) {
            w.and(x -> x.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getRealName, keyword)
                    .or().like(SysUser::getPhone, keyword));
        }
        if (role != null && !role.isEmpty()) {
            w.eq(SysUser::getRoleCode, role);
        }
        w.orderByAsc(SysUser::getId);
        Page<SysUser> p = userMapper.selectPage(new Page<>(page, size), w);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SysUser u : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("realName", u.getRealName());
            m.put("phone", u.getPhone());
            m.put("avatar", u.getAvatar());
            m.put("roleCode", u.getRoleCode());
            m.put("status", u.getStatus());
            m.put("lastLoginAt", u.getLastLoginAt());
            m.put("createTime", u.getCreateTime());
            rows.add(m);
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    /** 新建/编辑账号：编辑时密码留空表示不改 */
    @Transactional
    public Long saveUser(Map<String, Object> body) {
        Long id = ParamUtil.longVal(body.get("id"));
        String username = ParamUtil.str(body.get("username"));
        String role = ParamUtil.str(body.get("roleCode"));
        String password = ParamUtil.str(body.get("password"));
        if (username == null || username.isEmpty()) {
            throw new BizException(400, "请填写登录账号");
        }
        if (role == null || role.isEmpty()) {
            throw new BizException(400, "请选择角色");
        }
        if (id == null) {
            Long dup = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
            if (dup != null && dup > 0) {
                throw new BizException(400, "账号已存在");
            }
            SysUser u = new SysUser();
            u.setUsername(username);
            u.setPassword(encoder.encode(password == null || password.isEmpty() ? "123456" : password));
            u.setRealName(ParamUtil.str(body.get("realName")));
            u.setPhone(ParamUtil.str(body.get("phone")));
            u.setAvatar(ParamUtil.str(body.get("avatar")));
            u.setRoleCode(role);
            u.setStatus(1);
            u.setCreateTime(LocalDateTime.now());
            userMapper.insert(u);
            return u.getId();
        }
        SysUser u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(404, "账号不存在");
        }
        if ("admin".equals(u.getUsername()) && !"admin".equals(role)) {
            throw new BizException(400, "内置管理员账号不能改角色");
        }
        u.setRealName(ParamUtil.str(body.get("realName")));
        u.setPhone(ParamUtil.str(body.get("phone")));
        u.setRoleCode(role);
        if (password != null && !password.isEmpty()) {
            u.setPassword(encoder.encode(password));
        }
        userMapper.updateById(u);
        return u.getId();
    }

    public void toggleUser(Long id, Integer status) {
        SysUser u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(404, "账号不存在");
        }
        if ("admin".equals(u.getUsername())) {
            throw new BizException(400, "内置管理员账号不能禁用");
        }
        SysUser upd = new SysUser();
        upd.setId(id);
        upd.setStatus(status);
        userMapper.updateById(upd);
    }

    public void resetPassword(Long id, String password) {
        SysUser u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(404, "账号不存在");
        }
        SysUser upd = new SysUser();
        upd.setId(id);
        upd.setPassword(encoder.encode(password == null || password.isEmpty() ? "123456" : password));
        userMapper.updateById(upd);
    }

    public List<Map<String, Object>> roles() {
        List<SysRole> roles = roleMapper.selectList(Wrappers.<SysRole>lambdaQuery().orderByAsc(SysRole::getId));
        List<Map<String, Object>> list = new ArrayList<>();
        for (SysRole r : roles) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("code", r.getCode());
            m.put("name", r.getName());
            m.put("permissions", r.getPermissions());
            m.put("remark", r.getRemark());
            m.put("memberCount", userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                    .eq(SysUser::getRoleCode, r.getCode())));
            m.put("menuIds", roleMenuMapper.selectList(Wrappers.<SysRoleMenu>lambdaQuery()
                            .eq(SysRoleMenu::getRoleId, r.getId())).stream()
                    .map(SysRoleMenu::getMenuId).toList());
            list.add(m);
        }
        return list;
    }

    /** 分配菜单用的候选菜单：只返回 assignable=1 的项（菜单管理被隐藏） */
    public List<Map<String, Object>> menus(Integer assignable) {
        List<SysMenu> list = menuMapper.selectList(Wrappers.<SysMenu>lambdaQuery()
                .eq(assignable != null && assignable == 0, SysMenu::getAssignable, 0)
                .ne(assignable == null || assignable != 0, SysMenu::getAssignable, 0)
                .orderByAsc(SysMenu::getSort));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SysMenu m : list) {
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("id", m.getId());
            o.put("parentId", m.getParentId());
            o.put("name", m.getName());
            o.put("path", m.getPath());
            o.put("icon", m.getIcon());
            o.put("menuType", m.getMenuType());
            rows.add(o);
        }
        return rows;
    }

    @Transactional
    public void assignMenus(Long roleId, List<Long> menuIds) {
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(404, "角色不存在");
        }
        if ("admin".equals(role.getCode())) {
            throw new BizException(400, "管理员角色固定拥有全部菜单，不能调整");
        }
        roleMenuMapper.delete(Wrappers.<SysRoleMenu>lambdaQuery().eq(SysRoleMenu::getRoleId, roleId));
        if (menuIds != null) {
            for (Long mid : menuIds) {
                SysMenu m = menuMapper.selectById(mid);
                if (m == null || (m.getAssignable() != null && m.getAssignable() == 0)) {
                    continue;
                }
                SysRoleMenu rm = new SysRoleMenu();
                rm.setRoleId(roleId);
                rm.setMenuId(mid);
                roleMenuMapper.insert(rm);
            }
        }
    }

    public PageResult<Map<String, Object>> oplogs(Map<String, Object> q) {
        long page = Optional.ofNullable(ParamUtil.longVal(q.get("page"))).orElse(1L);
        long size = Math.min(Optional.ofNullable(ParamUtil.longVal(q.get("size"))).orElse(10L), 100L);
        String module = ParamUtil.str(q.get("module"));
        LambdaQueryWrapper<SysOperationLog> w = Wrappers.lambdaQuery();
        if (module != null && !module.isEmpty()) {
            w.eq(SysOperationLog::getModule, module);
        }
        w.orderByDesc(SysOperationLog::getCreateTime).orderByDesc(SysOperationLog::getId);
        Page<SysOperationLog> p = logMapper.selectPage(new Page<>(page, size), w);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SysOperationLog l : p.getRecords()) {
            SysUser u = l.getOperatorId() == null ? null : userMapper.selectById(l.getOperatorId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("operatorName", u == null ? "系统" : u.getRealName());
            m.put("module", l.getModule());
            m.put("action", l.getAction());
            m.put("requestUri", l.getRequestUri());
            m.put("requestMethod", l.getRequestMethod());
            m.put("ip", l.getIp());
            m.put("costMs", l.getCostMs());
            m.put("createTime", l.getCreateTime());
            rows.add(m);
        }
        return PageResult.of(rows, p.getTotal(), page, size);
    }

    public List<PriceRule> prices() {
        return priceMapper.selectList(Wrappers.<PriceRule>lambdaQuery().orderByAsc(PriceRule::getId));
    }

    public void savePrice(Map<String, Object> body) {
        String type = ParamUtil.str(body.get("serviceType"));
        java.math.BigDecimal price = ParamUtil.decimal(body.get("unitPrice"));
        if (type == null || type.isEmpty() || price == null || price.compareTo(java.math.BigDecimal.ZERO) <= 0) {
            throw new BizException(400, "请填写服务类型与有效单价");
        }
        PriceRule exists = priceMapper.selectOne(Wrappers.<PriceRule>lambdaQuery()
                .eq(PriceRule::getServiceType, type).last("limit 1"));
        PriceRule r = exists == null ? new PriceRule() : exists;
        r.setServiceType(type);
        r.setUnitPrice(price);
        r.setMinHours(Optional.ofNullable(ParamUtil.intVal(body.get("minHours"))).orElse(2));
        r.setRemark(ParamUtil.str(body.get("remark")));
        r.setStatus(1);
        if (exists == null) {
            r.setCreateTime(LocalDateTime.now());
            priceMapper.insert(r);
        } else {
            priceMapper.updateById(r);
        }
    }
}
