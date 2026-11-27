-- =====================================================================
-- V1__platform.sql  最小平台表（零脚手架自建壳）
-- 只建真正用到的 8 张表：用户/角色/菜单/关联/字典/操作日志
-- 约定：
--   1. 引擎 InnoDB，字符集 utf8mb4，排序 utf8mb4_0900_ai_ci
--   2. 表名/字段名一律小写蛇形（服务器 lower_case_table_names=1）
--   3. 主键 bigint 雪花（应用层 ASSIGN_ID），不自增
--   4. 公共字段：create_by/create_time/update_by/update_time/del_flag
-- =====================================================================

-- 用户表
CREATE TABLE IF NOT EXISTS sys_user (
    user_id       BIGINT       NOT NULL COMMENT '用户ID（雪花）',
    username      VARCHAR(64)  NOT NULL COMMENT '登录名',
    password      VARCHAR(100) NOT NULL COMMENT '密码（BCrypt）',
    nick_name     VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '昵称',
    email         VARCHAR(128) NOT NULL DEFAULT '' COMMENT '邮箱',
    phone         VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '手机号',
    status        CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
    create_by     VARCHAR(64)  NOT NULL DEFAULT '',
    create_time   DATETIME     NULL,
    update_by     VARCHAR(64)  NOT NULL DEFAULT '',
    update_time   DATETIME     NULL,
    del_flag      CHAR(1)      NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';

-- 角色表
CREATE TABLE IF NOT EXISTS sys_role (
    role_id       BIGINT       NOT NULL COMMENT '角色ID（雪花）',
    role_name     VARCHAR(64)  NOT NULL COMMENT '角色名称',
    role_key      VARCHAR(64)  NOT NULL COMMENT '角色标识（如 admin）',
    sort          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    status        CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
    create_by     VARCHAR(64)  NOT NULL DEFAULT '',
    create_time   DATETIME     NULL,
    update_by     VARCHAR(64)  NOT NULL DEFAULT '',
    update_time   DATETIME     NULL,
    del_flag      CHAR(1)      NOT NULL DEFAULT '0',
    PRIMARY KEY (role_id),
    UNIQUE KEY uk_role_key (role_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色表';

-- 菜单表（含目录/菜单/按钮）
CREATE TABLE IF NOT EXISTS sys_menu (
    menu_id       BIGINT       NOT NULL COMMENT '菜单ID（雪花）',
    menu_name     VARCHAR(64)  NOT NULL COMMENT '菜单名称',
    parent_id     BIGINT       NOT NULL DEFAULT 0 COMMENT '父菜单ID',
    sort          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    path          VARCHAR(200) NOT NULL DEFAULT '' COMMENT '路由地址',
    component     VARCHAR(200) NOT NULL DEFAULT '' COMMENT '组件路径',
    perms         VARCHAR(128) NOT NULL DEFAULT '' COMMENT '权限标识（如 md:eq:list）',
    menu_type     CHAR(1)      NOT NULL DEFAULT 'C' COMMENT '类型（M目录 C菜单 F按钮）',
    visible       CHAR(1)      NOT NULL DEFAULT '0' COMMENT '是否可见（0是 1否）',
    status        CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
    create_by     VARCHAR(64)  NOT NULL DEFAULT '',
    create_time   DATETIME     NULL,
    update_by     VARCHAR(64)  NOT NULL DEFAULT '',
    update_time   DATETIME     NULL,
    PRIMARY KEY (menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='菜单表';

-- 用户-角色关联
CREATE TABLE IF NOT EXISTS sys_user_role (
    id            BIGINT       NOT NULL COMMENT '主键（雪花）',
    user_id       BIGINT       NOT NULL,
    role_id       BIGINT       NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户角色关联';

-- 角色-菜单关联
CREATE TABLE IF NOT EXISTS sys_role_menu (
    id            BIGINT       NOT NULL COMMENT '主键（雪花）',
    role_id       BIGINT       NOT NULL,
    menu_id       BIGINT       NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色菜单关联';

-- 字典类型
CREATE TABLE IF NOT EXISTS sys_dict_type (
    dict_id       BIGINT       NOT NULL COMMENT '字典主键（雪花）',
    dict_name     VARCHAR(128) NOT NULL DEFAULT '' COMMENT '字典名称',
    dict_type     VARCHAR(128) NOT NULL COMMENT '字典类型（如 criticality）',
    status        CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
    create_by     VARCHAR(64)  NOT NULL DEFAULT '',
    create_time   DATETIME     NULL,
    update_by     VARCHAR(64)  NOT NULL DEFAULT '',
    update_time   DATETIME     NULL,
    remark        VARCHAR(255) NOT NULL DEFAULT '',
    PRIMARY KEY (dict_id),
    UNIQUE KEY uk_dict_type (dict_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典类型';

-- 字典数据
CREATE TABLE IF NOT EXISTS sys_dict_data (
    dict_code     BIGINT       NOT NULL COMMENT '字典数据主键（雪花）',
    dict_type     VARCHAR(128) NOT NULL COMMENT '字典类型',
    dict_label    VARCHAR(128) NOT NULL COMMENT '字典标签（中文展示）',
    dict_value    VARCHAR(128) NOT NULL COMMENT '字典键值（短码，入库）',
    sort          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    status        CHAR(1)      NOT NULL DEFAULT '0',
    create_by     VARCHAR(64)  NOT NULL DEFAULT '',
    create_time   DATETIME     NULL,
    update_by     VARCHAR(64)  NOT NULL DEFAULT '',
    update_time   DATETIME     NULL,
    PRIMARY KEY (dict_code),
    KEY idx_dict_type (dict_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典数据';

-- 操作日志
CREATE TABLE IF NOT EXISTS sys_oper_log (
    oper_id       BIGINT       NOT NULL COMMENT '日志主键（雪花）',
    title         VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '模块标题',
    business_type INT          NOT NULL DEFAULT 0 COMMENT '业务类型（0其它 1新增 2修改 3删除）',
    method        VARCHAR(128) NOT NULL DEFAULT '' COMMENT '请求方法',
    oper_name      VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '操作人员',
    oper_url      VARCHAR(255) NOT NULL DEFAULT '' COMMENT '请求URL',
    oper_ip       VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '主机IP',
    oper_param    VARCHAR(2000) NOT NULL DEFAULT '' COMMENT '请求参数',
    status        CHAR(1)      NOT NULL DEFAULT '0' COMMENT '状态（0正常 1异常）',
    error_msg     VARCHAR(2000) NOT NULL DEFAULT '' COMMENT '错误消息',
    oper_time     DATETIME     NULL COMMENT '操作时间',
    PRIMARY KEY (oper_id),
    KEY idx_oper_time (oper_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志';

-- =====================================================================
-- 种子：内置管理员（密码 admin123 的 BCrypt）与 admin 角色
-- 雪花ID固定为小整数，避免依赖应用层生成
-- =====================================================================
INSERT INTO sys_user (user_id, username, password, nick_name, status, create_time)
VALUES (1, 'admin', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '系统管理员', '0', NOW())
ON DUPLICATE KEY UPDATE nick_name = VALUES(nick_name);

INSERT INTO sys_role (role_id, role_name, role_key, sort, status, create_time)
VALUES (1, '超级管理员', 'admin', 0, '0', NOW())
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name);

INSERT INTO sys_user_role (id, user_id, role_id)
VALUES (1, 1, 1)
ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);
