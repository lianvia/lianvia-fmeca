package com.fmeca.framework.seq;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 编号序列访问（sys_seq 为全局表，不受工厂拦截器注入）。
 *
 * 两点与 docs/02 的原始写法不同，均为实测后修正：
 * 1) 合并为单条 INSERT ... ON DUPLICATE KEY UPDATE：
 *    "INSERT IGNORE 后再 UPDATE" 在并发下会因 S→X 锁升级死锁（50 线程实测触发）；
 * 2) 不用 LAST_INSERT_ID() 取号：sys_seq.id 是 AUTO_INCREMENT，
 *    插入分支会把 LAST_INSERT_ID 覆盖成自增 id（实测返回 101 而非 1）。
 *    改为 upsert 后直接读该行——此时行已被本事务 X 锁持有，读值安全。
 */
@Mapper
public interface SysSeqMapper {

    /** 行不存在则插入 current_value=1，存在则 +1（原子） */
    @Insert("INSERT INTO sys_seq(factory_id, seq_key, scope_code, prefix, width, current_value) "
            + "VALUES(#{factoryId}, #{seqKey}, #{scopeCode}, #{prefix}, #{width}, 1) "
            + "ON DUPLICATE KEY UPDATE current_value = current_value + 1")
    int nextValue(@Param("factoryId") Long factoryId,
                  @Param("seqKey") String seqKey,
                  @Param("scopeCode") String scopeCode,
                  @Param("prefix") String prefix,
                  @Param("width") int width);

    /** 读回自增后的值（本事务已持有该行 X 锁） */
    @Select("SELECT current_value FROM sys_seq "
            + "WHERE factory_id = #{factoryId} AND seq_key = #{seqKey} AND scope_code = #{scopeCode}")
    long currentValue(@Param("factoryId") Long factoryId,
                      @Param("seqKey") String seqKey,
                      @Param("scopeCode") String scopeCode);
}
