package com.fmeca.biz.exchange.service;

import com.fmeca.biz.exchange.support.DictLabelResolver;
import com.fmeca.biz.exchange.support.ImportCommitResult;
import com.fmeca.biz.exchange.support.ImportPreview;
import com.fmeca.biz.exchange.support.ImportRefs;
import com.fmeca.biz.exchange.support.RowError;
import com.fmeca.biz.exchange.support.SheetCode;
import com.fmeca.biz.exchange.support.SheetData;
import com.fmeca.biz.exchange.support.SheetReader;
import com.fmeca.biz.exchange.support.ImportStructureException;
import com.fmeca.framework.audit.Audit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 两阶段导入基类（M5-01，03 §5.10）。
 *
 * 预检六项：表头结构（SheetReader）/ 枚举值 / 编号格式 / 引用存在 / 必填 / 数值范围，
 * 由子类 convert() 实现；本类负责解析、行内去重、幂等三策略与事务边界。
 *
 * 提交语义：
 * - onlyPassed=false：任一行有预检错误 → 整批零写入（rolledBack=true）；
 * - onlyPassed=true：预检失败行跳过，通过行逐一写入；写入阶段 BizException 记为 failed 并继续，
 *   非 BizException（数据库层异常）向上抛出由事务整体回滚。
 */
@Slf4j
public abstract class AbstractSheetImporter<T> {

    /** 转换产物：bizNo 用于文件内去重与幂等比对 */
    public record Parsed<T>(String bizNo, T entity) {
    }

    /** 幂等策略 */
    public enum Mode { UPDATE, SKIP, CREATE }

    protected abstract SheetCode sheet();

    protected abstract List<String> headers();

    /** 逐行转换与预检；失败时往 errors 加行级错误并返回 null */
    protected abstract Parsed<T> convert(Map<String, String> row, int rowNo,
                                         ImportRefs refs, DictLabelResolver dict,
                                         List<RowError> errors);

    protected abstract T findExisting(String bizNo, ImportRefs refs);

    protected abstract void insert(T entity);

    protected abstract void update(T existing, T entity);

    /**
     * 预检：不落库。结构级失败只返回一条错误。
     */
    public ImportPreview preview(byte[] file) {
        List<RowError> errors = new ArrayList<>();
        int valid;
        List<Map<String, String>> previewRows = new ArrayList<>();
        SheetData data;
        try {
            data = read(bytesIn(file));
        } catch (ImportStructureException e) {
            return new ImportPreview(sheet().code(), sheet().label(), 0, 0, e.errors(), previewRows);
        }
        int total = data.rows().size();
        valid = 0;
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < total; i++) {
            int rowNo = i + 2;
            Map<String, String> row = data.rows().get(i);
            if (previewRows.size() < ImportPreview.PREVIEW_LIMIT) {
                previewRows.add(row);
            }
            int before = errors.size();
            Parsed<T> p = convert(row, rowNo, refs(), dict(), errors);
            if (p != null && p.bizNo() != null && !p.bizNo().isBlank()) {
                if (!seen.add(p.bizNo())) {
                    errors.add(new RowError(rowNo, bizNoColumn(), "文件内编号重复：" + p.bizNo()));
                    continue;
                }
            }
            if (errors.size() == before && p != null) {
                valid++;
            }
        }
        return new ImportPreview(sheet().code(), sheet().label(), total, valid, errors, previewRows);
    }

    /**
     * 提交：同文件重新解析（无状态两阶段），与预检同一套转换逻辑。
     */
    @Audit(bizType = "IMPORT", action = "COMMIT")
    @Transactional(rollbackFor = Exception.class)
    public ImportCommitResult commit(byte[] file, Mode mode, boolean onlyPassed) {
        ImportPreview pv = preview(file);
        if (!onlyPassed && !pv.errors().isEmpty()) {
            return new ImportCommitResult(sheet().code(), 0, 0, 0, pv.errors().size(),
                    pv.errors(), true);
        }

        int inserted = 0;
        int updated = 0;
        int skipped = 0;
        int failed = 0;
        List<RowError> errors = new ArrayList<>();
        // 提交阶段按"业务编号→实体"逐行处理；仅对预检通过的行执行
        SheetData data = read(bytesIn(file));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < data.rows().size(); i++) {
            int rowNo = i + 2;
            List<RowError> rowErrors = new ArrayList<>();
            Parsed<T> p;
            try {
                p = convert(data.rows().get(i), rowNo, refs(), dict(), rowErrors);
            } catch (RuntimeException e) {
                errors.add(new RowError(rowNo, "-", "解析异常：" + e.getMessage()));
                failed++;
                continue;
            }
            if (p == null || !rowErrors.isEmpty()) {
                errors.addAll(rowErrors);
                failed++;
                continue;
            }
            if (p.bizNo() != null && !p.bizNo().isBlank() && !seen.add(p.bizNo())) {
                errors.add(new RowError(rowNo, bizNoColumn(), "文件内编号重复：" + p.bizNo()));
                failed++;
                continue;
            }
            T existing = p.bizNo() == null || p.bizNo().isBlank() ? null : findExisting(p.bizNo(), refs());
            if (existing != null && mode == Mode.SKIP) {
                skipped++;
                continue;
            }
            if (existing != null && mode == Mode.CREATE) {
                errors.add(new RowError(rowNo, bizNoColumn(), "编号已存在（CREATE 策略不允许更新）：" + p.bizNo()));
                failed++;
                continue;
            }
            try {
                if (existing != null) {
                    update(existing, p.entity());
                    updated++;
                } else {
                    insert(p.entity());
                    inserted++;
                }
            } catch (RuntimeException e) {
                // 预检通过但写入仍失败（并发冲突/隐藏校验）：记录并继续，数据库异常则整体回滚
                errors.add(new RowError(rowNo, bizNoColumn(), "写入失败：" + detail(e)));
                failed++;
            }
        }
        return new ImportCommitResult(sheet().code(), inserted, updated, skipped, failed, errors, false);
    }

    protected String bizNoColumn() {
        return "编号";
    }

    /** 校验异常展开违规明细，其余取 message（便于导入报告直接定位） */
    private String detail(RuntimeException e) {
        if (e instanceof com.fmeca.framework.validation.ValidationException ve) {
            return ve.getViolations().stream()
                    .map(v -> v.field() + " " + v.message() + " [" + v.code() + "]")
                    .collect(java.util.stream.Collectors.joining("; "));
        }
        return e.getMessage();
    }

    protected abstract ImportRefs refs();

    protected abstract DictLabelResolver dict();

    private SheetData read(InputStream in) {
        return SheetReader.read(in, headers());
    }

    // ---------- 单元格解析工具（供子类使用） ----------

    protected String text(Map<String, String> row, String col) {
        return row.get(col) == null ? "" : row.get(col).trim();
    }

    protected Integer intVal(Map<String, String> row, String col, int rowNo,
                             List<RowError> errors, Integer min, Integer max) {
        String v = text(row, col);
        if (v.isEmpty()) {
            return null;
        }
        try {
            Integer i = Integer.valueOf(v.endsWith(".0") ? v.substring(0, v.length() - 2) : v);
            if (min != null && i < min || max != null && i > max) {
                errors.add(new RowError(rowNo, col, "超出范围 " + min + "~" + max + "：" + i));
                return null;
            }
            return i;
        } catch (NumberFormatException e) {
            errors.add(new RowError(rowNo, col, "不是整数：" + v));
            return null;
        }
    }

    protected BigDecimal decVal(Map<String, String> row, String col, int rowNo, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(v);
        } catch (NumberFormatException e) {
            errors.add(new RowError(rowNo, col, "不是数字：" + v));
            return null;
        }
    }

    protected LocalDate dateVal(Map<String, String> row, String col, int rowNo, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            return null;
        }
        String s = v.length() > 10 ? v.substring(0, 10) : v;
        for (String p : new String[]{"yyyy-MM-dd", "yyyy/M/d", "yyyy-M-d", "yyyy.MM.dd"}) {
            try {
                return LocalDate.parse(s, DateTimeFormatter.ofPattern(p));
            } catch (Exception ignore) {
                // 尝试下一种格式
            }
        }
        errors.add(new RowError(rowNo, col, "日期格式应为 yyyy-MM-dd：" + v));
        return null;
    }

    /** 三态字典（yn）：是/否/待确认 → Y/N/TBC；已是大写码则原样返回 */
    protected String ynVal(Map<String, String> row, String col, int rowNo, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            return null;
        }
        String code = dict().codeOf("yn", v);
        if (code != null) {
            return code;
        }
        if (v.equals("Y") || v.equals("N") || v.equals("TBC")) {
            return v;
        }
        errors.add(new RowError(rowNo, col, "枚举值应为 是/否/待确认：" + v));
        return null;
    }

    protected byte[] toBytes(InputStream in) {
        try {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new IllegalStateException("读取上传流失败", e);
        }
    }

    protected InputStream bytesIn(byte[] bytes) {
        return new ByteArrayInputStream(bytes);
    }
}
