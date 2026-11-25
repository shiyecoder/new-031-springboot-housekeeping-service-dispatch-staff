package com.housekeeping.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.housekeeping.common.BizException;
import com.housekeeping.common.JwtUtil;
import com.housekeeping.common.TokenStore;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.SysMenu;
import com.housekeeping.entity.SysRole;
import com.housekeeping.entity.SysRoleMenu;
import com.housekeeping.entity.SysUser;
import com.housekeeping.mapper.SysMenuMapper;
import com.housekeeping.mapper.SysRoleMapper;
import com.housekeeping.mapper.SysRoleMenuMapper;
import com.housekeeping.mapper.SysUserMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 认证与账号服务：登录、退出、资料、改密、按角色下发菜单。
 * 密码统一 BCrypt 存储，登录成功后签发 JWT（HS256），退出时把令牌加入黑名单。
 */
@Service
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final JwtUtil jwtUtil;
    private final TokenStore tokenStore;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthService(SysUserMapper userMapper, SysRoleMapper roleMapper, SysMenuMapper menuMapper,
                       SysRoleMenuMapper roleMenuMapper, JwtUtil jwtUtil, TokenStore tokenStore) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.jwtUtil = jwtUtil;
        this.tokenStore = tokenStore;
    }

    /** 登录：校验账号密码 → 更新最后登录时间 → 签发令牌 */
    public Map<String, Object> login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BizException(400, "请输入账号与密码");
        }
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, username.trim()).last("limit 1"));
        if (user == null) {
            throw new BizException(400, "账号不存在");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(403, "账号已被禁用，请联系管理员");
        }
        if (!encoder.matches(password, user.getPassword())) {
            throw new BizException(400, "密码不正确");
        }
        String token = jwtUtil.create(user.getId(), user.getUsername(), user.getRoleCode());
        SysUser upd = new SysUser();
        upd.setId(user.getId());
        upd.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(upd);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("userInfo", profileOf(user));
        data.put("permissions", permissionsOf(user.getRoleCode()));
        return data;
    }

    public void logout(String token) {
        if (token != null && !token.isEmpty()) {
            tokenStore.blacklist(token, jwtUtil.remainSeconds(token));
        }
    }

    /** 当前登录人资料 + 角色 + 权限点 */
    public Map<String, Object> profile() {
        SysUser user = userMapper.selectById(UserContext.userId());
        if (user == null) {
            throw new BizException(401, "账号不存在");
        }
        Map<String, Object> data = profileOf(user);
        SysRole role = roleByCode(user.getRoleCode());
        data.put("roleName", role == null ? "" : role.getName());
        data.put("permissions", permissionsOf(user.getRoleCode()));
        return data;
    }

    /** 修改个人资料：只允许改姓名、手机号、头像，账号与角色不可自改 */
    public void updateProfile(Map<String, Object> body) {
        SysUser upd = new SysUser();
        upd.setId(UserContext.userId());
        Object name = body.get("realName");
        Object phone = body.get("phone");
        Object avatar = body.get("avatar");
        if (name != null) {
            upd.setRealName(String.valueOf(name).trim());
        }
        if (phone != null) {
            String p = String.valueOf(phone).trim();
            if (!p.isEmpty() && !p.matches("^1[3-9]\\d{9}$")) {
                throw new BizException(400, "手机号格式不正确");
            }
            upd.setPhone(p.isEmpty() ? null : p);
        }
        if (avatar != null) {
            upd.setAvatar(String.valueOf(avatar));
        }
        userMapper.updateById(upd);
    }

    public void changePassword(String oldPassword, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new BizException(400, "新密码至少 6 位");
        }
        SysUser user = userMapper.selectById(UserContext.userId());
        if (user == null || !encoder.matches(oldPassword == null ? "" : oldPassword, user.getPassword())) {
            throw new BizException(400, "原密码不正确");
        }
        SysUser upd = new SysUser();
        upd.setId(user.getId());
        upd.setPassword(encoder.encode(newPassword));
        userMapper.updateById(upd);
    }

    /** 角色 → 可见菜单（顶级在前，子项挂在 children 上） */
    public List<Map<String, Object>> menus() {
        String roleCode = UserContext.roleCode();
        SysRole role = roleByCode(roleCode);
        if (role == null) {
            return Collections.emptyList();
        }
        List<Long> menuIds = roleMenuMapper.selectList(Wrappers.<SysRoleMenu>lambdaQuery()
                        .eq(SysRoleMenu::getRoleId, role.getId())).stream()
                .map(SysRoleMenu::getMenuId).collect(Collectors.toList());
        if (menuIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<SysMenu> list = menuMapper.selectList(Wrappers.<SysMenu>lambdaQuery()
                .in(SysMenu::getId, menuIds)
                .eq(SysMenu::getVisible, 1)
                .orderByAsc(SysMenu::getSort));
        List<Map<String, Object>> roots = new ArrayList<>();
        for (SysMenu m : list) {
            if (m.getParentId() != null && m.getParentId() == 0) {
                roots.add(toMenuNode(m, list));
            }
        }
        return roots;
    }

    /** 供拦截器复用：按编码取角色 */
    public SysRole roleByCode(String code) {
        return roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getCode, code).last("limit 1"));
    }

    /** 权限点：permissions 存的是 JSON 数组字符串，转成列表下发 */
    public List<String> permissionsOf(String roleCode) {
        SysRole role = roleByCode(roleCode);
        if (role == null || role.getPermissions() == null) {
            return Collections.emptyList();
        }
        List<String> list = new ArrayList<>();
        for (String s : role.getPermissions().replace("[", "").replace("]", "").replace("\"", "").split(",")) {
            if (!s.isBlank()) {
                list.add(s.trim());
            }
        }
        return list;
    }

    private Map<String, Object> profileOf(SysUser user) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("username", user.getUsername());
        m.put("realName", user.getRealName());
        m.put("phone", user.getPhone());
        m.put("avatar", user.getAvatar());
        m.put("roleCode", user.getRoleCode());
        m.put("lastLoginAt", user.getLastLoginAt());
        m.put("createTime", user.getCreateTime());
        return m;
    }

    private Map<String, Object> toMenuNode(SysMenu m, List<SysMenu> all) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", m.getId());
        node.put("name", m.getName());
        node.put("path", m.getPath());
        node.put("icon", m.getIcon());
        node.put("permission", m.getPermission());
        List<Map<String, Object>> children = new ArrayList<>();
        for (SysMenu c : all) {
            if (c.getParentId() != null && c.getParentId().equals(m.getId())) {
                children.add(toMenuNode(c, all));
            }
        }
        node.put("children", children);
        return node;
    }
}
