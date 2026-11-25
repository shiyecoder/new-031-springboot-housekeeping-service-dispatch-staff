package com.housekeeping.common;

import com.housekeeping.entity.SysOperationLog;
import com.housekeeping.mapper.SysOperationLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;

/**
 * 操作日志切面：拦截带 @LogOperation 的方法，记录模块、动作、URI、耗时。
 * 日志写入失败不影响主流程（try/catch 吞掉）。
 */
@Slf4j
@Aspect
@Component
public class OperationLogAspect {

    private final SysOperationLogMapper logMapper;

    public OperationLogAspect(SysOperationLogMapper logMapper) {
        this.logMapper = logMapper;
    }

    @Around("@annotation(anno)")
    public Object around(ProceedingJoinPoint pjp, LogOperation anno) throws Throwable {
        long begin = System.currentTimeMillis();
        try {
            return pjp.proceed();
        } finally {
            try {
                SysOperationLog row = new SysOperationLog();
                UserContext.LoginUser u = UserContext.getOrNull();
                row.setOperatorId(u == null ? null : u.getUserId());
                row.setModule(anno.module());
                row.setAction(anno.action());
                ServletRequestAttributes attrs =
                        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                if (attrs != null) {
                    HttpServletRequest req = attrs.getRequest();
                    row.setRequestUri(req.getRequestURI());
                    row.setRequestMethod(req.getMethod());
                    row.setIp(clientIp(req));
                }
                row.setParams(buildParams(pjp.getArgs()));
                row.setCostMs((int) (System.currentTimeMillis() - begin));
                row.setCreateTime(LocalDateTime.now());
                logMapper.insert(row);
            } catch (Exception e) {
                log.warn("操作日志写入失败：{}", e.getMessage());
            }
        }
    }

    private String buildParams(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Object a : args) {
            if (a == null) {
                continue;
            }
            String name = a.getClass().getSimpleName();
            if (name.contains("Request") || name.contains("Response")
                    || name.contains("MultipartFile")) {
                sb.append(name).append(";");
            } else {
                String s = String.valueOf(a);
                sb.append(s.length() > 300 ? s.substring(0, 300) + "…" : s).append(";");
            }
        }
        return sb.length() > 900 ? sb.substring(0, 900) : sb.toString();
    }

    private String clientIp(HttpServletRequest req) {
        String ip = req.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty()) {
            ip = req.getRemoteAddr();
        }
        return ip != null && ip.contains(",") ? ip.split(",")[0].trim() : ip;
    }
}
