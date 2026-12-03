package com.fmeca.admin.release;

import com.fmeca.biz.release.entity.*;
import com.fmeca.biz.release.service.ReleaseBatchService;
import com.fmeca.common.api.Result;
import com.fmeca.framework.validation.Violation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 发布批次、检查、会签、问题与门禁（M4-04） */
@RestController
@RequestMapping("/release")
@RequiredArgsConstructor
public class ReleaseController {

    private final ReleaseBatchService batchService;

    @GetMapping("/batches")
    public Result<List<WfReleaseBatch>> batches(@RequestParam(required = false) String status) {
        return Result.ok(batchService.list(status));
    }

    @GetMapping("/batches/{id}")
    public Result<WfReleaseBatch> batch(@PathVariable Long id) {
        return Result.ok(batchService.get(id));
    }

    @PostMapping("/batches")
    public Result<WfReleaseBatch> create(@RequestParam(required = false) String batchName,
                                         @RequestBody(required = false) String scopeJson) {
        return Result.ok(batchService.create(batchName, scopeJson));
    }

    @GetMapping("/batches/{id}/docs")
    public Result<List<WfReleaseDoc>> docs(@PathVariable Long id) {
        return Result.ok(batchService.docs(id));
    }

    @PostMapping("/batches/{id}/docs/{docNo}")
    public Result<WfReleaseDoc> includeDoc(@PathVariable Long id, @PathVariable String docNo) {
        return Result.ok(batchService.includeDoc(id, docNo));
    }

    @DeleteMapping("/batches/{id}/docs/{docNo}")
    public Result<Void> removeDoc(@PathVariable Long id, @PathVariable String docNo) {
        batchService.removeDoc(id, docNo);
        return Result.ok(null);
    }

    @GetMapping("/batches/{id}/checks")
    public Result<List<WfCheckItem>> checks(@PathVariable Long id) {
        return Result.ok(batchService.checks(id));
    }

    @PutMapping("/batches/{id}/checks/{checkId}")
    public Result<WfCheckItem> saveCheck(@PathVariable Long id, @PathVariable Long checkId,
                                         @RequestParam String result,
                                         @RequestParam(required = false) String evidence,
                                         @RequestParam(required = false) Long ownerId,
                                         @RequestParam(required = false) String checkedDate) {
        return Result.ok(batchService.saveCheck(id, checkId, result, evidence, ownerId,
                checkedDate == null || checkedDate.isBlank() ? null : LocalDate.parse(checkedDate)));
    }

    @GetMapping("/batches/{id}/approvals")
    public Result<List<WfApproval>> approvals(@PathVariable Long id) {
        return Result.ok(batchService.approvals(id));
    }

    @PutMapping("/batches/{id}/approvals")
    public Result<WfApproval> saveApproval(@PathVariable Long id,
                                           @RequestParam String discipline,
                                           @RequestParam(required = false) Long approverId,
                                           @RequestParam(required = false) String opinion,
                                           @RequestParam String result) {
        return Result.ok(batchService.saveApproval(id, discipline, approverId, opinion, result));
    }

    @GetMapping("/issues")
    public Result<List<WfIssue>> allIssues() {
        return Result.ok(batchService.issues(null));
    }

    @GetMapping("/batches/{id}/issues")
    public Result<List<WfIssue>> issues(@PathVariable Long id) {
        return Result.ok(batchService.issues(id));
    }

    @PostMapping("/batches/{id}/issues")
    public Result<WfIssue> createIssue(@PathVariable Long id,
                                       @RequestParam String issueDesc,
                                       @RequestParam(required = false) String impact,
                                       @RequestParam(required = false) Long ownerId) {
        return Result.ok(batchService.createIssue(id, issueDesc, impact, ownerId));
    }

    @PutMapping("/issues/{issueId}")
    public Result<WfIssue> updateIssue(@PathVariable Long issueId,
                                       @RequestParam String status,
                                       @RequestParam(required = false) String closeEvidence,
                                       @RequestParam(required = false) Long acceptedBy,
                                       @RequestParam(required = false) String reviewDate) {
        return Result.ok(batchService.updateIssue(issueId, status, closeEvidence, acceptedBy,
                reviewDate == null || reviewDate.isBlank() ? null : LocalDate.parse(reviewDate)));
    }

    /** 15 项闭环检查模板（M5-04） */
    @GetMapping("/check-tpls")
    public Result<List<SysCheckTpl>> checkTemplates() {
        return Result.ok(batchService.checkTemplates());
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(batchService.stats());
    }

    @GetMapping("/batches/{id}/gate")
    public Result<List<Violation>> gate(@PathVariable Long id) {
        return Result.ok(batchService.gate(id));
    }

    @PostMapping("/batches/{id}/to-signing")
    public Result<WfReleaseBatch> toSigning(@PathVariable Long id) {
        return Result.ok(batchService.toSigning(id));
    }

    @PostMapping("/batches/{id}/to-approving")
    public Result<WfReleaseBatch> toApproving(@PathVariable Long id) {
        return Result.ok(batchService.toApproving(id));
    }

    @PostMapping("/batches/{id}/approve")
    public Result<WfReleaseBatch> approve(@PathVariable Long id,
                                          @RequestParam(required = false) String controlledLocation) {
        return Result.ok(batchService.approve(id, controlledLocation));
    }

    @PostMapping("/batches/{id}/reject")
    public Result<WfReleaseBatch> reject(@PathVariable Long id, @RequestParam String reason) {
        return Result.ok(batchService.reject(id, reason));
    }
}
