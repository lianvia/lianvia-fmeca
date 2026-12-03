package com.fmeca.biz.exchange.seedpack;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fmeca.biz.analysis.sod.entity.SodCriteria;
import com.fmeca.biz.analysis.sod.entity.SodRule;
import com.fmeca.biz.analysis.sod.entity.SodVersion;
import com.fmeca.biz.analysis.sod.mapper.SodCriteriaMapper;
import com.fmeca.biz.analysis.sod.mapper.SodRuleMapper;
import com.fmeca.biz.analysis.sod.mapper.SodVersionMapper;
import com.fmeca.biz.exchange.support.SeedPackParamMapper;
import com.fmeca.biz.release.entity.SysCheckTpl;
import com.fmeca.biz.release.mapper.SysCheckTplMapper;
import com.fmeca.biz.support.tpl.entity.TplFmea;
import com.fmeca.biz.support.tpl.entity.TplPackage;
import com.fmeca.biz.support.tpl.entity.TplSop;
import com.fmeca.biz.support.tpl.entity.TplStd;
import com.fmeca.biz.support.tpl.mapper.TplFmeaMapper;
import com.fmeca.biz.support.tpl.mapper.TplPackageMapper;
import com.fmeca.biz.support.tpl.mapper.TplSopMapper;
import com.fmeca.biz.support.tpl.mapper.TplStdMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.exchange.support.SeedPackPreview;
import com.fmeca.biz.exchange.support.SeedPackResult;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.sys.domain.SysDictData;
import com.fmeca.framework.sys.mapper.SysDictDataMapper;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 种子差异包（M5-05，P3 缩小版标准包 FR-12.1/12.2）。
 *
 * 导出：全局方法基线（字典/SOD 判据/参数/15 项检查/模板库）序列化为 zip（每表一个 JSON）；
 * 预检：按自然键 diff 三类（新增/修改/未变）；提交：ADD_ONLY 只插入、MERGE 插入+更新。
 * 与 Flyway 种子同口径：ODKU 空更新语义由 MERGE 显式选择，ADD_ONLY 保护目标实例界面编辑。
 */
@Service
public class SeedPackService {

    /** 内容比对时忽略的字段（id/审计/快照类） */
    private static final Set<String> IGNORED = Set.of(
            "id", "factoryId", "rev", "deleted", "createdAt", "updatedAt", "createdBy", "updatedBy");

    private final ObjectMapper objectMapper;
    private final SysDictDataMapper dictMapper;
    private final SodVersionMapper sodVersionMapper;
    private final SodCriteriaMapper sodCriteriaMapper;
    private final SodRuleMapper sodRuleMapper;
    private final SysCheckTplMapper checkTplMapper;
    private final TplPackageMapper tplPackageMapper;
    private final TplFmeaMapper tplFmeaMapper;
    private final TplStdMapper tplStdMapper;
    private final TplSopMapper tplSopMapper;
    private final SeedPackParamMapper paramMapper;

    public SeedPackService(ObjectMapper objectMapper, SysDictDataMapper dictMapper,
                           SodVersionMapper sodVersionMapper, SodCriteriaMapper sodCriteriaMapper,
                           SodRuleMapper sodRuleMapper, SysCheckTplMapper checkTplMapper,
                           TplPackageMapper tplPackageMapper, TplFmeaMapper tplFmeaMapper,
                           TplStdMapper tplStdMapper, TplSopMapper tplSopMapper,
                           SeedPackParamMapper paramMapper) {
        this.objectMapper = objectMapper;
        this.dictMapper = dictMapper;
        this.sodVersionMapper = sodVersionMapper;
        this.sodCriteriaMapper = sodCriteriaMapper;
        this.sodRuleMapper = sodRuleMapper;
        this.checkTplMapper = checkTplMapper;
        this.tplPackageMapper = tplPackageMapper;
        this.tplFmeaMapper = tplFmeaMapper;
        this.tplStdMapper = tplStdMapper;
        this.tplSopMapper = tplSopMapper;
        this.paramMapper = paramMapper;
    }

    // ==================== 导出 ====================

    public byte[] export() {
        Map<String, Object> pack = new LinkedHashMap<>();
        pack.put("packVersion", "1.0");
        pack.put("exportedAt", Instant.now().toString());

        Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
        tables.put("sys_dict_data", entities(dictMapper.selectList(new LambdaQueryWrapper<>()),
                m -> key(m, "dictType", "dictLabel"), null, null));
        tables.put("sod_version", entities(sodVersionMapper.selectList(new LambdaQueryWrapper<SodVersion>()
                        .eq(SodVersion::getFactoryId, 0L)),
                m -> key(m, "version"), null, null));
        tables.put("sod_criteria", entities(sodCriteriaMapper.selectList(new LambdaQueryWrapper<>()),
                m -> criteriaKey(m), "versionId", "version"));
        tables.put("sod_rule", entities(sodRuleMapper.selectList(new LambdaQueryWrapper<>()),
                m -> key(m, "ruleNo"), "versionId", "version"));
        tables.put("sys_check_tpl", entities(checkTplMapper.selectList(new LambdaQueryWrapper<>()),
                m -> key(m, "itemNo"), null, null));
        tables.put("sys_param", paramMapper.listGlobal().stream().map(this::clean).toList());
        tables.put("tpl_package", entities(tplPackageMapper.selectList(new LambdaQueryWrapper<TplPackage>()
                        .eq(TplPackage::getFactoryId, 0L)),
                m -> pkgKey(m), null, null));
        tables.put("tpl_fmea", entities(tplFmeaMapper.selectList(new LambdaQueryWrapper<>()),
                m -> childKey(m), "packageId", "pkgKey"));
        tables.put("tpl_std", entities(tplStdMapper.selectList(new LambdaQueryWrapper<>()),
                m -> childKey(m), "packageId", "pkgKey"));
        tables.put("tpl_sop", entities(tplSopMapper.selectList(new LambdaQueryWrapper<>()),
                m -> childSopKey(m), "packageId", "pkgKey"));
        pack.put("tables", tables);

        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("exportedAt", pack.get("exportedAt"));
        Map<String, Integer> counts = new LinkedHashMap<>();
        tables.forEach((k, v) -> counts.put(k, v.size()));
        manifest.put("counts", counts);
        pack.put("manifest", manifest);

        return zip(pack);
    }

    /** 实体转 Map：剥离审计字段；childRef 非空时把父 id 换成自然键 */
    private List<Map<String, Object>> entities(List<?> list, Function<Map<String, Object>, String> keyFn,
                                               String idField, String keyField) {
        Map<String, String> idToKey = new HashMap<>();
        if (idField != null) {
            if ("versionId".equals(idField)) {
                for (SodVersion v : sodVersionMapper.selectList(new LambdaQueryWrapper<>())) {
                    idToKey.put(String.valueOf(v.getId()), v.getVersion());
                }
            } else {
                for (TplPackage p : tplPackageMapper.selectList(new LambdaQueryWrapper<>())) {
                    idToKey.put(String.valueOf(p.getId()), p.getTplNo() + "|" + p.getVersion());
                }
            }
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object e : list) {
            Map<String, Object> m = clean(objectMapper.convertValue(e, Map.class));
            if (idField != null) {
                m.put(keyField, idToKey.get(String.valueOf(m.remove(idField))));
            }
            rows.add(m);
        }
        return rows;
    }

    /** 去掉比对无关字段（导出侧） */
    private Map<String, Object> clean(Map<String, Object> m) {
        Map<String, Object> c = new LinkedHashMap<>();
        m.forEach((k, v) -> {
            if (!IGNORED.contains(k)) {
                c.put(k, v);
            }
        });
        return c;
    }

    private static final String CHILD_SEP = " >> ";

    private static String key(Map<String, Object> m, String... cols) {
        StringBuilder sb = new StringBuilder();
        for (String c : cols) {
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(m.get(c) == null ? "" : String.valueOf(m.get(c)));
        }
        return sb.toString();
    }

    private String criteriaKey(Map<String, Object> m) {
        Object verId = m.get("versionId");
        String ver = "";
        if (verId != null) {
            SodVersion v = sodVersionMapper.selectById(((Number) verId).longValue());
            ver = v == null ? "?" : v.getVersion();
        }
        return ver + "/" + m.get("kind") + "/" + m.get("score");
    }

    private String pkgKey(Map<String, Object> m) {
        return m.get("tplNo") + "|" + m.get("version");
    }

    private String childKey(Map<String, Object> m) {
        return pkgKeyOf(m.get("packageId")) + CHILD_SEP + m.get("seqNo");
    }

    private String childSopKey(Map<String, Object> m) {
        return pkgKeyOf(m.get("packageId")) + CHILD_SEP + m.get("tplSopNo") + CHILD_SEP + m.get("stepNo");
    }

    private String pkgKeyOf(Object packageId) {
        TplPackage p = tplPackageMapper.selectById(((Number) packageId).longValue());
        return p == null ? "?" : p.getTplNo() + "|" + p.getVersion();
    }

    // ==================== 解析 ====================

    private Map<String, List<Map<String, Object>>> unzip(byte[] bytes) {
        Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                String name = e.getName();
                if (!name.endsWith(".json")) {
                    continue;
                }
                String table = name.substring(name.lastIndexOf('/') + 1, name.length() - 5);
                String json = new String(zin.readAllBytes(), StandardCharsets.UTF_8);
                if (table.equals("manifest") || table.equals("pack")) {
                    continue;
                }
                List<Map<String, Object>> rows = objectMapper.readValue(json,
                        objectMapper.getTypeFactory().constructParametricType(List.class, Map.class));
                tables.put(table, rows);
            }
        } catch (Exception ex) {
            throw new BizException("SEEDPACK_UNZIP_FAILED", "种子包解析失败：" + ex.getMessage());
        }
        return tables;
    }

    private byte[] zip(Map<String, Object> pack) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             ZipOutputStream zout = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            ZipEntry manifest = new ZipEntry("manifest.json");
            zout.putNextEntry(manifest);
            zout.write(objectMapper.writeValueAsBytes(pack.get("manifest")));
            zout.closeEntry();
            @SuppressWarnings("unchecked")
            Map<String, List<Map<String, Object>>> tables = (Map<String, List<Map<String, Object>>>) pack.get("tables");
            for (Map.Entry<String, List<Map<String, Object>>> e : tables.entrySet()) {
                zout.putNextEntry(new ZipEntry("tables/" + e.getKey() + ".json"));
                zout.write(objectMapper.writeValueAsBytes(e.getValue()));
                zout.closeEntry();
            }
            zout.finish();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new BizException("SEEDPACK_ZIP_FAILED", "种子包打包失败：" + ex.getMessage());
        }
    }

    // ==================== diff 引擎 ====================

    private record Diff(int added, int updated, int unchanged, List<String> actions) {
    }

    /** rows:  [key -> content];  existing: [key -> id or content-map] */
    private Diff diffTable(String table, Map<String, Map<String, Object>> rows,
                           Function<String, Map<String, Object>> existingContent) {
        int added = 0;
        int updated = 0;
        int unchanged = 0;
        List<String> actions = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> e : rows.entrySet()) {
            Map<String, Object> existing = existingContent.apply(e.getKey());
            if (existing == null) {
                added++;
                actions.add("新增: " + e.getKey());
            } else if (normalized(existing).equals(normalized(e.getValue()))) {
                unchanged++;
            } else {
                updated++;
                actions.add("修改: " + e.getKey());
            }
        }
        return new Diff(added, updated, unchanged, actions);
    }

    private Map<String, Object> normalized(Map<String, Object> m) {
        Map<String, Object> c = new LinkedHashMap<>();
        m.forEach((k, v) -> {
            if (!IGNORED.contains(k) && !"pkgKey".equals(k)) {
                c.put(k, normVal(v));
            }
        });
        return c;
    }

    /** 数值统一口径：JSON 往返会把小数值变 Integer、库内是 Long，统一成字符串比较 */
    private Object normVal(Object v) {
        if (v == null) {
            return "";
        }
        if (v instanceof Number n) {
            return java.math.BigDecimal.valueOf(n.doubleValue()).stripTrailingZeros().toPlainString();
        }
        return v;
    }

    // ==================== 预检 / 提交 ====================

    public SeedPackPreview preview(byte[] pack) {
        Map<String, List<Map<String, Object>>> tables = unzip(pack);
        int total = 0;
        List<SeedPackPreview.TableDiff> diffs = new ArrayList<>();
        for (Map.Entry<String, List<Map<String, Object>>> e : tables.entrySet()) {
            Map<String, Map<String, Object>> byKey = indexRows(e.getKey(), e.getValue());
            total += byKey.size();
            Diff d = diffTable(e.getKey(), byKey, key -> existingContent(e.getKey(), key));
            diffs.add(new SeedPackPreview.TableDiff(e.getKey(), d.added(), d.updated(), d.unchanged(), d.actions()));
        }
        return new SeedPackPreview(total, diffs);
    }

    @SuppressWarnings("unchecked")
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public SeedPackResult commit(byte[] pack, String mode) {
        if (mode == null || (!mode.equals("ADD_ONLY") && !mode.equals("MERGE"))) {
            throw new BizException("SEEDPACK_MODE_INVALID", "mode 只能是 ADD_ONLY 或 MERGE");
        }
        Map<String, List<Map<String, Object>>> tables = unzip(pack);
        int insertedTotal = 0;
        int updatedTotal = 0;
        List<SeedPackResult.TableResult> results = new ArrayList<>();
        for (Map.Entry<String, List<Map<String, Object>>> e : tables.entrySet()) {
            Map<String, Map<String, Object>> byKey = indexRows(e.getKey(), e.getValue());
            int inserted = 0;
            int updated = 0;
            for (Map.Entry<String, Map<String, Object>> row : byKey.entrySet()) {
                Map<String, Object> existing = existingContent(e.getKey(), row.getKey());
                if (existing == null) {
                    insertRow(e.getKey(), row.getKey(), row.getValue());
                    inserted++;
                } else if (mode.equals("MERGE")
                        && !normalized(existing).equals(normalized(row.getValue()))) {
                    updateRow(e.getKey(), row.getKey(), row.getValue());
                    updated++;
                }
            }
            insertedTotal += inserted;
            updatedTotal += updated;
            results.add(new SeedPackResult.TableResult(e.getKey(), inserted, updated));
        }
        return new SeedPackResult(mode, insertedTotal, updatedTotal, results);
    }

    // ==================== 每表：索引 / 现状 / 写入 ====================

    private Map<String, Map<String, Object>> indexRows(String table, List<Map<String, Object>> rows) {
        Map<String, Map<String, Object>> m = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            m.put(naturalKey(table, row), row);
        }
        return m;
    }

    private String naturalKey(String table, Map<String, Object> row) {
        return switch (table) {
            case "sys_dict_data" -> key(row, "dictType", "dictLabel");
            case "sod_version" -> key(row, "version");
            case "sod_criteria" -> key(row, "version", "kind", "score");
            case "sod_rule" -> key(row, "version", "ruleNo");
            case "sys_check_tpl" -> key(row, "itemNo");
            case "sys_param" -> key(row, "paramKey");
            case "tpl_package" -> (row.get("tplNo") == null ? "" : row.get("tplNo")) + "|"
                    + (row.get("version") == null ? "" : row.get("version"));
            case "tpl_fmea", "tpl_std" -> row.get("pkgKey") + CHILD_SEP + row.get("seqNo");
            case "tpl_sop" -> row.get("pkgKey") + CHILD_SEP + row.get("tplSopNo") + CHILD_SEP + row.get("stepNo");
            default -> throw new BizException("SEEDPACK_TABLE_INVALID", "未知种子表：" + table);
        };
    }

    /** 目标实例中该自然键的当前内容（比对用）；不存在返回 null */
    private Map<String, Object> existingContent(String table, String key) {
        return switch (table) {
            case "sys_dict_data" -> {
                String[] p = key.split("/", 2);
                SysDictData d = dictMapper.selectOne(new LambdaQueryWrapper<SysDictData>()
                        .eq(SysDictData::getDictType, p[0]).eq(SysDictData::getDictLabel, p[1]));
                yield d == null ? null : clean(objectMapper.convertValue(d, Map.class));
            }
            case "sod_version" -> {
                SodVersion v = sodVersionMapper.selectOne(new LambdaQueryWrapper<SodVersion>()
                        .eq(SodVersion::getFactoryId, 0L).eq(SodVersion::getVersion, key));
                yield v == null ? null : clean(objectMapper.convertValue(v, Map.class));
            }
            case "sod_criteria" -> {
                String[] p = key.split("/", 3);
                SodVersion v = sodVersion(p[0]);
                if (v == null) yield null;
                SodCriteria c = sodCriteriaMapper.selectOne(new LambdaQueryWrapper<SodCriteria>()
                        .eq(SodCriteria::getVersionId, v.getId())
                        .eq(SodCriteria::getKind, p[1]).eq(SodCriteria::getScore, Integer.valueOf(p[2])));
                yield c == null ? null : withVersion(clean(objectMapper.convertValue(c, Map.class)), v.getVersion());
            }
            case "sod_rule" -> {
                String[] p = key.split("/", 2);
                SodVersion v = sodVersion(p[0]);
                if (v == null) yield null;
                SodRule r = sodRuleMapper.selectOne(new LambdaQueryWrapper<SodRule>()
                        .eq(SodRule::getVersionId, v.getId()).eq(SodRule::getRuleNo, p[1]));
                yield r == null ? null : withVersion(clean(objectMapper.convertValue(r, Map.class)), v.getVersion());
            }
            case "sys_check_tpl" -> {
                SysCheckTpl t = checkTplMapper.selectOne(new LambdaQueryWrapper<SysCheckTpl>()
                        .eq(SysCheckTpl::getItemNo, Integer.valueOf(key)));
                yield t == null ? null : clean(objectMapper.convertValue(t, Map.class));
            }
            case "sys_param" -> paramMapper.findByKey(key) == null ? null : clean(paramMapper.findByKey(key));
            case "tpl_package" -> {
                String[] p = key.split("\\|", 2);
                TplPackage t = tplPackageMapper.selectOne(new LambdaQueryWrapper<TplPackage>()
                        .eq(TplPackage::getFactoryId, 0L)
                        .eq(TplPackage::getTplNo, p[0]).eq(TplPackage::getVersion, p[1]));
                yield t == null ? null : clean(objectMapper.convertValue(t, Map.class));
            }
            case "tpl_fmea", "tpl_std", "tpl_sop" -> childContent(table, key);
            default -> null;
        };
    }

    private Map<String, Object> childContent(String table, String key) {
        int sep = key.indexOf(CHILD_SEP);
        if (sep < 0) {
            return null;
        }
        TplPackage pkg = pkgByPkgKey(key.substring(0, sep));
        if (pkg == null) {
            return null;
        }
        String pkgKey = pkg.getTplNo() + "|" + pkg.getVersion();
        String rest = key.substring(sep + CHILD_SEP.length());
        return switch (table) {
            case "tpl_fmea" -> {
                TplFmea f = tplFmeaMapper.selectOne(new LambdaQueryWrapper<TplFmea>()
                        .eq(TplFmea::getPackageId, pkg.getId()).eq(TplFmea::getSeqNo, Integer.valueOf(rest)));
                yield f == null ? null : withPkgKey(clean(objectMapper.convertValue(f, Map.class)), pkgKey);
            }
            case "tpl_std" -> {
                TplStd s = tplStdMapper.selectOne(new LambdaQueryWrapper<TplStd>()
                        .eq(TplStd::getPackageId, pkg.getId()).eq(TplStd::getSeqNo, Integer.valueOf(rest)));
                yield s == null ? null : withPkgKey(clean(objectMapper.convertValue(s, Map.class)), pkgKey);
            }
            default -> {
                String[] pp = rest.split(CHILD_SEP);
                TplSop s = tplSopMapper.selectOne(new LambdaQueryWrapper<TplSop>()
                        .eq(TplSop::getPackageId, pkg.getId())
                        .eq(TplSop::getTplSopNo, pp[0]).eq(TplSop::getStepNo, Integer.valueOf(pp[1])));
                yield s == null ? null : withPkgKey(clean(objectMapper.convertValue(s, Map.class)), pkgKey);
            }
        };
    }

    /** 比对口径统一：库内行的 versionId → version（与导出一致） */
    private Map<String, Object> withVersion(Map<String, Object> m, String version) {
        m.remove("versionId");
        m.put("version", version);
        return m;
    }

    /** 比对口径统一：库内行的 packageId → pkgKey（与导出一致） */
    private Map<String, Object> withPkgKey(Map<String, Object> m, String pkgKey) {
        m.remove("packageId");
        m.put("pkgKey", pkgKey);
        return m;
    }

    private TplPackage pkgByPkgKey(String pkgKey) {
        String[] p = pkgKey.split("\\|", 2);
        if (p.length < 2) {
            return null;
        }
        return tplPackageMapper.selectOne(new LambdaQueryWrapper<TplPackage>()
                .eq(TplPackage::getFactoryId, 0L)
                .eq(TplPackage::getTplNo, p[0]).eq(TplPackage::getVersion, p[1]));
    }

    private SodVersion sodVersion(String version) {
        return sodVersionMapper.selectOne(new LambdaQueryWrapper<SodVersion>()
                .eq(SodVersion::getFactoryId, 0L).eq(SodVersion::getVersion, version));
    }

    // ---------- 写入 ----------

    private void insertRow(String table, String key, Map<String, Object> content) {
        switch (table) {
            case "sys_dict_data" -> {
                SysDictData d = toEntity(content, SysDictData.class);
                d.setDictCode(null);
                dictMapper.insert(d);
            }
            case "sod_version" -> {
                SodVersion v = toEntity(content, SodVersion.class);
                v.setId(null);
                v.setFactoryId(0L);
                sodVersionMapper.insert(v);
            }
            case "sod_criteria" -> {
                String ver = String.valueOf(content.get("version"));
                SodVersion v = sodVersion(ver);
                if (v == null) {
                    throw new BizException("SEEDPACK_SOD_VERSION_MISSING", "判据版本不存在，请先导入 sod_version：" + ver);
                }
                SodCriteria c = toEntity(content, SodCriteria.class);
                c.setId(null);
                c.setVersionId(v.getId());
                sodCriteriaMapper.insert(c);
            }
            case "sod_rule" -> {
                String ver = String.valueOf(content.get("version"));
                SodVersion v = sodVersion(ver);
                if (v == null) {
                    throw new BizException("SEEDPACK_SOD_VERSION_MISSING", "判据版本不存在，请先导入 sod_version：" + ver);
                }
                SodRule r = toEntity(content, SodRule.class);
                r.setId(null);
                r.setVersionId(v.getId());
                sodRuleMapper.insert(r);
            }
            case "sys_check_tpl" -> {
                SysCheckTpl t = toEntity(content, SysCheckTpl.class);
                t.setId(null);
                checkTplMapper.insert(t);
            }
            case "sys_param" -> paramMapper.insertRow(key,
                    String.valueOf(content.getOrDefault("paramValue", "")),
                    content.get("remark") == null ? "" : String.valueOf(content.get("remark")));
            case "tpl_package" -> {
                TplPackage p = toEntity(content, TplPackage.class);
                p.setId(null);
                p.setFactoryId(0L);
                tplPackageMapper.insert(p);
            }
            case "tpl_fmea" -> {
                TplPackage pkg = pkgByPkgKey(String.valueOf(content.get("pkgKey")));
                TplFmea f = toEntity(content, TplFmea.class);
                f.setId(null);
                f.setFactoryId(0L);
                f.setPackageId(pkg.getId());
                tplFmeaMapper.insert(f);
            }
            case "tpl_std" -> {
                TplPackage pkg = pkgByPkgKey(String.valueOf(content.get("pkgKey")));
                TplStd s = toEntity(content, TplStd.class);
                s.setId(null);
                s.setFactoryId(0L);
                s.setPackageId(pkg.getId());
                tplStdMapper.insert(s);
            }
            case "tpl_sop" -> {
                TplPackage pkg = pkgByPkgKey(String.valueOf(content.get("pkgKey")));
                TplSop s = toEntity(content, TplSop.class);
                s.setId(null);
                s.setFactoryId(0L);
                s.setPackageId(pkg.getId());
                tplSopMapper.insert(s);
            }
            default -> throw new BizException("SEEDPACK_TABLE_INVALID", "未知种子表：" + table);
        }
    }

    private void updateRow(String table, String key, Map<String, Object> content) {
        switch (table) {
            case "sys_dict_data" -> {
                String[] p = key.split("/", 2);
                SysDictData existing = dictMapper.selectOne(new LambdaQueryWrapper<SysDictData>()
                        .eq(SysDictData::getDictType, p[0]).eq(SysDictData::getDictLabel, p[1]));
                SysDictData d = toEntity(content, SysDictData.class);
                d.setDictCode(existing.getDictCode());
                dictMapper.updateById(d);
            }
            case "sys_check_tpl" -> {
                SysCheckTpl existing = checkTplMapper.selectOne(new LambdaQueryWrapper<SysCheckTpl>()
                        .eq(SysCheckTpl::getItemNo, Integer.valueOf(key)));
                SysCheckTpl t = toEntity(content, SysCheckTpl.class);
                t.setId(existing.getId());
                checkTplMapper.updateById(t);
            }
            case "sys_param" -> paramMapper.updateRow(key,
                    String.valueOf(content.getOrDefault("paramValue", "")),
                    content.get("remark") == null ? "" : String.valueOf(content.get("remark")));
            case "tpl_package" -> {
                TplPackage existing = pkgByPkgKey(key);
                TplPackage p = toEntity(content, TplPackage.class);
                p.setId(existing.getId());
                p.setFactoryId(0L);
                tplPackageMapper.updateById(p);
            }
            case "sod_version" -> {
                SodVersion existing = sodVersion(key);
                SodVersion v = toEntity(content, SodVersion.class);
                v.setId(existing.getId());
                v.setFactoryId(0L);
                sodVersionMapper.updateById(v);
            }
            case "sod_criteria" -> {
                String[] p = key.split("/", 3);
                SodVersion v = sodVersion(p[0]);
                SodCriteria existing = sodCriteriaMapper.selectOne(new LambdaQueryWrapper<SodCriteria>()
                        .eq(SodCriteria::getVersionId, v.getId())
                        .eq(SodCriteria::getKind, p[1]).eq(SodCriteria::getScore, Integer.valueOf(p[2])));
                SodCriteria c = toEntity(content, SodCriteria.class);
                c.setId(existing.getId());
                c.setVersionId(v.getId());
                sodCriteriaMapper.updateById(c);
            }
            case "sod_rule" -> {
                String[] p = key.split("/", 2);
                SodVersion v = sodVersion(p[0]);
                SodRule existing = sodRuleMapper.selectOne(new LambdaQueryWrapper<SodRule>()
                        .eq(SodRule::getVersionId, v.getId()).eq(SodRule::getRuleNo, p[1]));
                SodRule r = toEntity(content, SodRule.class);
                r.setId(existing.getId());
                r.setVersionId(v.getId());
                sodRuleMapper.updateById(r);
            }
            case "tpl_fmea" -> {
                TplPackage pkg = pkgByPkgKey(String.valueOf(content.get("pkgKey")));
                Integer seq = Integer.valueOf(key.substring(key.indexOf(CHILD_SEP) + CHILD_SEP.length()));
                TplFmea existing = tplFmeaMapper.selectOne(new LambdaQueryWrapper<TplFmea>()
                        .eq(TplFmea::getPackageId, pkg.getId()).eq(TplFmea::getSeqNo, seq));
                TplFmea f = toEntity(content, TplFmea.class);
                f.setId(existing.getId());
                f.setFactoryId(0L);
                f.setPackageId(pkg.getId());
                tplFmeaMapper.updateById(f);
            }
            case "tpl_std" -> {
                TplPackage pkg = pkgByPkgKey(String.valueOf(content.get("pkgKey")));
                Integer seq = Integer.valueOf(key.substring(key.indexOf(CHILD_SEP) + CHILD_SEP.length()));
                TplStd existing = tplStdMapper.selectOne(new LambdaQueryWrapper<TplStd>()
                        .eq(TplStd::getPackageId, pkg.getId()).eq(TplStd::getSeqNo, seq));
                TplStd s = toEntity(content, TplStd.class);
                s.setId(existing.getId());
                s.setFactoryId(0L);
                s.setPackageId(pkg.getId());
                tplStdMapper.updateById(s);
            }
            case "tpl_sop" -> {
                TplPackage pkg = pkgByPkgKey(String.valueOf(content.get("pkgKey")));
                String rest = key.substring(key.indexOf(CHILD_SEP) + CHILD_SEP.length());
                String[] pp = rest.split(CHILD_SEP);
                TplSop existing = tplSopMapper.selectOne(new LambdaQueryWrapper<TplSop>()
                        .eq(TplSop::getPackageId, pkg.getId())
                        .eq(TplSop::getTplSopNo, pp[0]).eq(TplSop::getStepNo, Integer.valueOf(pp[1])));
                TplSop s = toEntity(content, TplSop.class);
                s.setId(existing.getId());
                s.setFactoryId(0L);
                s.setPackageId(pkg.getId());
                tplSopMapper.updateById(s);
            }
            default -> throw new BizException("SEEDPACK_TABLE_INVALID", "未知种子表：" + table);
        }
    }

    private <T> T toEntity(Map<String, Object> content, Class<T> clazz) {
        Map<String, Object> copy = new HashMap<>(content);
        copy.remove("pkgKey");
        return objectMapper.convertValue(copy, clazz);
    }
}
