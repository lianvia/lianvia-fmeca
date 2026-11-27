package com.fmeca.admin.md;

import com.fmeca.biz.analysis.md.entity.Post;
import com.fmeca.biz.analysis.md.service.PostService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 责任岗位（M1-04）。
 * /options 供标准/策略页面的岗位下拉使用，只返回启用岗位；
 * 历史单据按岗位码显示名称时走 /by-code/{code}，停用岗位也能取到。
 */
@RestController
@RequestMapping("/md/post")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    /** 管理列表：默认含停用岗位 */
    @GetMapping("/list")
    public Result<List<Post>> list(@RequestParam(required = false) Boolean onlyEnabled,
                                   @RequestParam(required = false) String keyword) {
        return Result.ok(postService.list(onlyEnabled, keyword));
    }

    /** 下拉选项：只返回启用岗位 */
    @GetMapping("/options")
    public Result<List<Post>> options() {
        return Result.ok(postService.options());
    }

    @GetMapping("/{id}")
    public Result<Post> get(@PathVariable Long id) {
        return Result.ok(postService.get(id));
    }

    @GetMapping("/by-code/{postCode}")
    public Result<Post> getByCode(@PathVariable String postCode) {
        return Result.ok(postService.getByCode(postCode));
    }

    @PostMapping
    public Result<Post> create(@RequestBody Post body) {
        return Result.ok(postService.create(body));
    }

    @PutMapping("/{id}")
    public Result<Post> update(@PathVariable Long id, @RequestBody Post body) {
        return Result.ok(postService.update(id, body));
    }

    /** 启停：enabled=0 停用 / 1 启用 */
    @PutMapping("/{id}/enabled")
    public Result<Post> changeEnabled(@PathVariable Long id, @RequestParam boolean enabled) {
        return Result.ok(postService.changeEnabled(id, enabled));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        postService.delete(id);
        return Result.ok();
    }
}
