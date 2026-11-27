package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.md.entity.Post;
import com.fmeca.biz.analysis.md.mapper.PostMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 责任岗位（M1-04）。
 *
 * - 岗位码厂内唯一，创建后不可修改（标准/策略会按码引用）；
 * - 停用只影响下拉（enabled=0 不出现在 /options），历史数据仍可按码查到名称；
 * - 本类不含 factory_id 条件，隔离由 TenantLineInnerInterceptor 注入。
 */
@Service
@RequiredArgsConstructor
public class PostService {

    /** 岗位码：大写字母/数字开头，只允许 A-Z 0-9 - _ */
    public static final String POST_CODE_REGEX = "^[A-Z0-9][A-Z0-9_-]{0,31}$";

    private static final Pattern POST_CODE = Pattern.compile(POST_CODE_REGEX);

    private final PostMapper postMapper;

    /** 管理列表：默认含停用岗位（历史数据仍要能显示名称） */
    public List<Post> list(Boolean onlyEnabled, String keyword) {
        LambdaQueryWrapper<Post> qw = new LambdaQueryWrapper<>();
        if (Boolean.TRUE.equals(onlyEnabled)) {
            qw.eq(Post::getEnabled, 1);
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like(Post::getPostName, k).or().like(Post::getPostCode, k));
        }
        qw.orderByAsc(Post::getSortNo, Post::getId);
        return postMapper.selectList(qw);
    }

    /** 下拉选项：只返回启用岗位 */
    public List<Post> options() {
        return list(true, null);
    }

    public Post get(Long id) {
        Post post = postMapper.selectById(id);
        if (post == null) {
            throw new BizException("POST_NOT_FOUND", "岗位不存在：" + id);
        }
        return post;
    }

    /** 按岗位码取（含已停用），用于历史单据显示名称 */
    public Post getByCode(String postCode) {
        Post post = postMapper.selectOne(new LambdaQueryWrapper<Post>()
                .eq(Post::getPostCode, normalizeCode(postCode))
                .last("LIMIT 1"));
        if (post == null) {
            throw new BizException("POST_NOT_FOUND", "岗位不存在：" + postCode);
        }
        return post;
    }

    @Audit(bizType = "POST", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public Post create(Post input) {
        String code = normalizeCode(input.getPostCode());
        String name = requireName(input.getPostName());
        int sortNo = input.getSortNo() == null ? 0 : input.getSortNo();

        Post exists = postMapper.selectByCodeIncludingDeleted(code);
        if (exists != null) {
            // 唯一键不含 deleted：软删行仍占着岗位码，这里复活
            if (exists.getDeleted() == null || exists.getDeleted() == 0) {
                throw new BizException("POST_CODE_DUPLICATE", "岗位码已存在：" + code);
            }
            postMapper.revive(exists.getId(), name, sortNo, currentUserId());
            AuditContext.bizNo(code);
            return get(exists.getId());
        }

        Post post = new Post();
        post.setPostCode(code);
        post.setPostName(name);
        post.setSortNo(sortNo);
        post.setEnabled(1);
        post.setRev(0);
        post.setDeleted(0);
        postMapper.insert(post);
        AuditContext.bizNo(code);
        return post;
    }

    @Audit(bizType = "POST", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public Post update(Long id, Post input) {
        Post old = get(id);
        if (input.getPostCode() != null && !input.getPostCode().isBlank()
                && !normalizeCode(input.getPostCode()).equals(old.getPostCode())) {
            throw new BizException("POST_CODE_IMMUTABLE", "岗位码不允许修改（已被标准/策略引用）：" + old.getPostCode());
        }
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getPostCode());
        old.setPostName(requireName(input.getPostName()));
        if (input.getSortNo() != null) {
            old.setSortNo(input.getSortNo());
        }
        postMapper.updateById(old);
        return old;
    }

    @Audit(bizType = "POST", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public Post changeEnabled(Long id, boolean enabled) {
        Post old = get(id);
        int target = enabled ? 1 : 0;
        if (old.getEnabled() != null && old.getEnabled() == target) {
            return old;
        }
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getPostCode());

        Post upd = new Post();
        upd.setId(id);
        upd.setEnabled(target);
        upd.setRev(old.getRev());
        postMapper.updateById(upd);

        old.setEnabled(target);
        return old;
    }

    @Audit(bizType = "POST", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Post old = get(id);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getPostCode());
        postMapper.deleteById(id);
    }

    // ------------------------------------------------------------------

    private String normalizeCode(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase();
        if (code.isEmpty()) {
            throw new BizException("POST_CODE_REQUIRED", "岗位码不能为空");
        }
        if (!POST_CODE.matcher(code).matches()) {
            throw new BizException("POST_CODE_INVALID", "岗位码只允许大写字母、数字、- 和 _，长度不超过 32");
        }
        return code;
    }

    private String requireName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            throw new BizException("POST_NAME_REQUIRED", "岗位名称不能为空");
        }
        if (name.length() > 64) {
            throw new BizException("POST_NAME_TOO_LONG", "岗位名称不能超过 64 字");
        }
        return name;
    }

    private Long currentUserId() {
        try {
            Object id = cn.dev33.satoken.stp.StpUtil.getLoginIdDefaultNull();
            return id == null ? 0L : Long.valueOf(id.toString());
        } catch (Exception e) {
            return 0L;
        }
    }
}
