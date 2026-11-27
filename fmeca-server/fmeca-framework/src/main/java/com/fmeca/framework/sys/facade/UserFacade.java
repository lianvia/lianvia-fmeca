package com.fmeca.framework.sys.facade;

/**
 * 用户门面：业务层通过此接口访问用户信息，不直接依赖 sys_user 实体细节。
 * 将来换认证实现（如换成 Spring Security）时，业务层无感知。
 */
public interface UserFacade {

    /** 按用户ID取昵称（不存在返回 null） */
    String getNickName(Long userId);

    /** 当前登录用户ID（未登录返回 null） */
    Long currentUserId();

    /** 当前登录用户名 */
    String currentUsername();
}
