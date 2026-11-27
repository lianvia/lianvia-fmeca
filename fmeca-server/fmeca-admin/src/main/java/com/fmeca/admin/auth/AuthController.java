package com.fmeca.admin.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.common.api.Result;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.sys.domain.SysUser;
import com.fmeca.framework.sys.mapper.SysUserMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 登录接口。
 * 单机单人系统，先做最朴素的账号密码登录（BCrypt 校验）。
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final SysUserMapper sysUserMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody LoginBody body) {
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
        return Result.ok(Map.of(
                "token", token,
                "userId", user.getUserId(),
                "nickName", user.getNickName()
        ));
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
        private String username;
        private String password;
    }
}
