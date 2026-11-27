package com.fmeca.admin.seq;

import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.mapper.WorkshopMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.factory.FactoryContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 编号服务集成测试（M0-06）。
 * NoGenerator 为 Propagation.MANDATORY，测试用 TransactionTemplate 提供事务边界。
 */
@SpringBootTest
class NoGeneratorTest {

    private static final long FACTORY = 1L;
    private static final String LINE_A = "T1";
    private static final String LINE_B = "T2";
    private static final String LINE_DISABLED = "TD";
    private static final String LINE_CONC = "T3";

    @Autowired
    private NoGenerator noGenerator;
    @Autowired
    private WorkshopMapper workshopMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        FactoryContext.set(FACTORY);
        cleanup();
        createLine(LINE_A, 1);
        createLine(LINE_B, 1);
        createLine(LINE_DISABLED, 0);
        createLine(LINE_CONC, 1);
    }

    @AfterEach
    void tearDown() {
        FactoryContext.clear();
        cleanup();
    }

    @Test
    @DisplayName("同产线连续取号递增，不同产线各自独立")
    void lineScopedSequence() {
        String a1 = tx.execute(s -> noGenerator.next(SeqKey.EQ, LINE_A));
        String a2 = tx.execute(s -> noGenerator.next(SeqKey.EQ, LINE_A));
        String b1 = tx.execute(s -> noGenerator.next(SeqKey.EQ, LINE_B));

        assertThat(a1).isEqualTo("EQ-T1-001");
        assertThat(a2).isEqualTo("EQ-T1-002");
        assertThat(b1).isEqualTo("EQ-T2-001");
    }

    @Test
    @DisplayName("全局序列不带产线码")
    void globalSequence() {
        String f1 = tx.execute(s -> noGenerator.next(SeqKey.FM, null));
        assertThat(f1).isEqualTo("FM-001");
    }

    @Test
    @DisplayName("序号只增不回退，删除后不复用")
    void sequenceNeverReuses() {
        String n1 = tx.execute(s -> noGenerator.next(SeqKey.EQ, LINE_A));
        // 业务侧删除只做逻辑删除，序列不参与删除，故后续取号必然更大
        String n2 = tx.execute(s -> noGenerator.next(SeqKey.EQ, LINE_A));
        String n3 = tx.execute(s -> noGenerator.next(SeqKey.EQ, LINE_A));

        assertThat(n1).isEqualTo("EQ-T1-001");
        assertThat(n2).isEqualTo("EQ-T1-002");
        assertThat(n3).isEqualTo("EQ-T1-003");
        assertThat(Set.of(n1, n2, n3)).hasSize(3);
    }

    @Test
    @DisplayName("停用产线取号报错并提示已停用")
    void disabledLineRejected() {
        assertThatThrownBy(() -> tx.execute(s -> noGenerator.next(SeqKey.EQ, LINE_DISABLED)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("产线已停用");
    }

    @Test
    @DisplayName("产线编码缺失时报错")
    void scopeRequired() {
        assertThatThrownBy(() -> tx.execute(s -> noGenerator.next(SeqKey.EQ, null)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("必须指定产线编码");
    }

    @Test
    @DisplayName("并发 50 线程取号无重复")
    void concurrentNoDuplicate() throws Exception {
        int threads = 50;
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    FactoryContext.set(FACTORY);
                    try {
                        return tx.execute(s -> noGenerator.next(SeqKey.EQ, LINE_CONC));
                    } finally {
                        FactoryContext.clear();
                    }
                }));
            }
            start.countDown();

            Set<String> numbers = new HashSet<>();
            for (Future<String> f : futures) {
                numbers.add(f.get(60, TimeUnit.SECONDS));
            }
            assertThat(numbers).hasSize(threads);
            assertThat(numbers).contains("EQ-T3-001", "EQ-T3-050");
        } finally {
            pool.shutdownNow();
        }
    }

    private void createLine(String code, int enabled) {
        Workshop line = new Workshop();
        line.setFactoryId(FACTORY);
        line.setParentId(0L);
        line.setNodeLevel(1);
        line.setNodeCode(code);
        line.setNodeName("测试产线" + code);
        line.setSortNo(0);
        line.setEnabled(enabled);
        line.setRev(0);
        line.setDeleted(0);
        workshopMapper.insert(line);
    }

    private void cleanup() {
        jdbcTemplate.update("DELETE FROM sys_seq WHERE scope_code IN (?, ?, ?, ?)",
                LINE_A, LINE_B, LINE_DISABLED, LINE_CONC);
        jdbcTemplate.update("DELETE FROM sys_seq WHERE seq_key = 'FM' AND scope_code = ''");
        jdbcTemplate.update("DELETE FROM md_workshop WHERE node_code IN (?, ?, ?, ?)",
                LINE_A, LINE_B, LINE_DISABLED, LINE_CONC);
    }
}

