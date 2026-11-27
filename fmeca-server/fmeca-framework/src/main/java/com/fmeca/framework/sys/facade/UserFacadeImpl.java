package com.fmeca.framework.sys.facade;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.framework.sys.domain.SysUser;
import com.fmeca.framework.sys.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserFacadeImpl implements UserFacade {

    private final SysUserMapper sysUserMapper;

    @Override
    public String getNickName(Long userId) {
        if (userId == null) {
            return null;
        }
        SysUser u = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getNickName)
                .eq(SysUser::getUserId, userId));
        return u == null ? null : u.getNickName();
    }

    @Override
    public Long currentUserId() {
        try {
            Object loginId = StpUtil.getLoginIdDefaultNull();
            return loginId == null ? null : Long.valueOf(loginId.toString());
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public String currentUsername() {
        Long uid = currentUserId();
        return uid == null ? null : getNickName(uid);
    }
}
