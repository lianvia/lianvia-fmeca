package com.fmeca.admin.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.common.api.Result;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.factory.SysUserFactoryMapper;
import com.fmeca.framework.sys.domain.SysUser;
import com.fmeca.framework.sys.mapper.SysUserMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 登录接口。
 * 单机单人系统，先做最朴素的账号密码登录（BCrypt 校验）。
 * 登录后返回可访问工厂列表，前端据此让用户选择当前工厂（X-Factory-Id）。
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final SysUserMapper sysUserMapper;
    private final SysUserFactoryMapper sysUserFactoryMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginBody body) {
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, body.getUsername()));
        if (user == null || !"0".equals(user.getStatus())) {
            throw new BizException("AUTH_FAIL", "用户不存在或已停用");
        }
        if (!passwordEncoder.matches(body.getPassword(), user.getPassword())) {
            throw new BizException("AUTH_FAIL", "密码错误");
        }
        StpUtil.login(user.getUserId());
        StpUtil.getSession().set("username", user.getUsername());
        String token = StpUtil.getTokenValue();

        List<Long> factoryIds = sysUserFactoryMapper.selectFactoryIds(user.getUserId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("userId", user.getUserId());
        data.put("nickName", user.getNickName());
        data.put("factoryIds", factoryIds);
        return Result.ok(data);
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        StpUtil.logout();
        return Result.ok();
    }

    @GetMapping("/info")
    public Result<Map<String, Object>> info() {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = sysUserMapper.selectById(userId);
        return Result.ok(Map.of(
                "userId", userId,
                "username", user.getUsername(),
                "nickName", user.getNickName()
        ));
    }

    @Data
    public static class LoginBody {

        @NotBlank(message = "用户名不能为空")
        private String username;

        @NotBlank(message = "密码不能为空")
        private String password;
    }
}
