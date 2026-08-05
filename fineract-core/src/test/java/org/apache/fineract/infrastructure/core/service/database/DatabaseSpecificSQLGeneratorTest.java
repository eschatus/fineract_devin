/**
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.fineract.infrastructure.core.service.database;

import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mockito;

public class DatabaseSpecificSQLGeneratorTest {

    private final DatabaseTypeResolver databaseTypeResolver = Mockito.mock(DatabaseTypeResolver.class);
    private final RoutingDataSource dataSource = Mockito.mock(RoutingDataSource.class);
    private final DatabaseSpecificSQLGenerator databaseSpecificSQLGenerator = new DatabaseSpecificSQLGenerator(databaseTypeResolver,
            dataSource);

    private void mockDialect(DatabaseType dialect) {
        Mockito.when(databaseTypeResolver.databaseType()).thenReturn(dialect);
        Mockito.when(databaseTypeResolver.isMySQL()).thenReturn(dialect.isMySql());
        Mockito.when(databaseTypeResolver.isPostgreSQL()).thenReturn(dialect.isPostgres());
        Mockito.when(databaseTypeResolver.isOracle()).thenReturn(dialect.isOracle());
    }

    @Test
    public void testCountQueryResultOnEmptyString() {
        String sql = "";
        String countQuery = databaseSpecificSQLGenerator.countQueryResult(sql);
        Assertions.assertEquals("SELECT COUNT(*) FROM () AS temp", countQuery);
    }

    @Test
    public void testCountQueryResultOnSqlWithoutLimitOrOffset() {
        String sql = "SELECT 1 FROM test_table WHERE asd=2";
        String countQuery = databaseSpecificSQLGenerator.countQueryResult(sql);
        Assertions.assertEquals("SELECT COUNT(*) FROM (" + sql + ") AS temp", countQuery);
    }

    @Test
    public void testCountQueryResultOnSqlWithLimit() {
        String sql = "SELECT 1 FROM test_table WHERE asd=2 LIMIT 2";
        String countQuery = databaseSpecificSQLGenerator.countQueryResult(sql);
        Assertions.assertEquals("SELECT COUNT(*) FROM (SELECT 1 FROM test_table WHERE asd=2) AS temp", countQuery);
    }

    @Test
    public void testCountQueryResultOnSqlWithOffset() {
        String sql = "SELECT 1 FROM test_table WHERE asd=2 OFFSET 2";
        String countQuery = databaseSpecificSQLGenerator.countQueryResult(sql);
        Assertions.assertEquals("SELECT COUNT(*) FROM (SELECT 1 FROM test_table WHERE asd=2) AS temp", countQuery);
    }

    @Test
    public void testCountQueryResultOnSqlWithLimitAndOffset() {
        String sql = "SELECT 1 FROM test_table WHERE asd=2 OFFSET 2 LIMIT 50";
        String countQuery = databaseSpecificSQLGenerator.countQueryResult(sql);
        Assertions.assertEquals("SELECT COUNT(*) FROM (SELECT 1 FROM test_table WHERE asd=2) AS temp", countQuery);
    }

    @Test
    public void testOracleCountQueryResultRemovesOffsetAndFetch() {
        mockDialect(DatabaseType.ORACLE);
        String sql = "SELECT 1 FROM test_table WHERE asd=2 OFFSET 2 ROWS FETCH NEXT 50 ROWS ONLY";
        Assertions.assertEquals("SELECT COUNT(*) FROM (SELECT 1 FROM test_table WHERE asd=2) temp",
                databaseSpecificSQLGenerator.countQueryResult(sql));
    }

    @Test
    public void testEscape() {
        mockDialect(DatabaseType.MYSQL);
        Assertions.assertEquals("`col`", databaseSpecificSQLGenerator.escape("col"));
        mockDialect(DatabaseType.POSTGRESQL);
        Assertions.assertEquals("\"col\"", databaseSpecificSQLGenerator.escape("col"));
        mockDialect(DatabaseType.ORACLE);
        Assertions.assertEquals("\"col\"", databaseSpecificSQLGenerator.escape("col"));
    }

    @Test
    public void testGroupConcat() {
        mockDialect(DatabaseType.MYSQL);
        Assertions.assertEquals("GROUP_CONCAT(col)", databaseSpecificSQLGenerator.groupConcat("col"));
        mockDialect(DatabaseType.POSTGRESQL);
        Assertions.assertEquals("STRING_AGG(col::varchar, ',')", databaseSpecificSQLGenerator.groupConcat("col"));
        mockDialect(DatabaseType.ORACLE);
        Assertions.assertEquals("LISTAGG(TO_CHAR(col), ',')", databaseSpecificSQLGenerator.groupConcat("col"));
    }

    @Test
    public void testLimit() {
        mockDialect(DatabaseType.MYSQL);
        Assertions.assertEquals("LIMIT 10,50", databaseSpecificSQLGenerator.limit(50, 10));
        mockDialect(DatabaseType.POSTGRESQL);
        Assertions.assertEquals("LIMIT 50 OFFSET 10", databaseSpecificSQLGenerator.limit(50, 10));
        mockDialect(DatabaseType.ORACLE);
        Assertions.assertEquals("OFFSET 10 ROWS FETCH NEXT 50 ROWS ONLY", databaseSpecificSQLGenerator.limit(50, 10));
    }

    @Test
    public void testDateDiff() {
        mockDialect(DatabaseType.MYSQL);
        Assertions.assertEquals("DATEDIFF(a, b)", databaseSpecificSQLGenerator.dateDiff("a", "b"));
        mockDialect(DatabaseType.POSTGRESQL);
        Assertions.assertEquals("EXTRACT(DAY FROM (a::TIMESTAMP - b::TIMESTAMP))", databaseSpecificSQLGenerator.dateDiff("a", "b"));
        mockDialect(DatabaseType.ORACLE);
        Assertions.assertEquals("(TRUNC(a) - TRUNC(b))", databaseSpecificSQLGenerator.dateDiff("a", "b"));
    }

    @Test
    public void testSubDate() {
        mockDialect(DatabaseType.MYSQL);
        Assertions.assertEquals("DATE_SUB(a, INTERVAL 2 DAY)", databaseSpecificSQLGenerator.subDate("a", "2", "DAY"));
        mockDialect(DatabaseType.POSTGRESQL);
        Assertions.assertEquals("(a::TIMESTAMP - 2 * INTERVAL '1 DAY')", databaseSpecificSQLGenerator.subDate("a", "2", "DAY"));
        mockDialect(DatabaseType.ORACLE);
        Assertions.assertEquals("(a - 2 * INTERVAL '1' DAY)", databaseSpecificSQLGenerator.subDate("a", "2", "DAY"));
    }

    @Test
    public void testCasts() {
        mockDialect(DatabaseType.ORACLE);
        Assertions.assertEquals("CAST(a AS VARCHAR2(4000))", databaseSpecificSQLGenerator.castChar("a"));
        Assertions.assertEquals("CAST(a AS INTEGER)", databaseSpecificSQLGenerator.castInteger("a"));
        Assertions.assertEquals("a", databaseSpecificSQLGenerator.castJson("a"));
        Assertions.assertEquals("SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA')", databaseSpecificSQLGenerator.currentSchema());
    }

    @Test
    public void testOracleIncrementDateByOneDay() {
        mockDialect(DatabaseType.ORACLE);
        Assertions.assertEquals(" col+1", databaseSpecificSQLGenerator.incrementDateByOneDay("col"));
    }

    @Test
    public void testOracleIn() {
        mockDialect(DatabaseType.ORACLE);
        Assertions.assertEquals("id IN (?,?)", databaseSpecificSQLGenerator.in("id", List.of(1L, 2L)));
        Assertions.assertArrayEquals(new Object[] { 1L, 2L }, databaseSpecificSQLGenerator.inParametersFor(List.of(1L, 2L)));
    }

    @ParameterizedTest
    @EnumSource(DatabaseType.class)
    public void testEveryDialectIsSupported(DatabaseType dialect) {
        mockDialect(dialect);
        Assertions.assertNotNull(databaseSpecificSQLGenerator.limit(10, 0));
        Assertions.assertNotNull(databaseSpecificSQLGenerator.groupConcat("col"));
        Assertions.assertNotNull(databaseSpecificSQLGenerator.castChar("col"));
        Assertions.assertNotNull(databaseSpecificSQLGenerator.castInteger("col"));
        Assertions.assertNotNull(databaseSpecificSQLGenerator.castJson("col"));
        Assertions.assertNotNull(databaseSpecificSQLGenerator.currentSchema());
        Assertions.assertNotNull(databaseSpecificSQLGenerator.dateDiff("a", "b"));
        Assertions.assertNotNull(databaseSpecificSQLGenerator.subDate("a", "1", "DAY"));
        Assertions.assertNotNull(databaseSpecificSQLGenerator.incrementDateByOneDay("col"));
        Assertions.assertNotNull(databaseSpecificSQLGenerator.calcFoundRows());
        Assertions.assertNotNull(databaseSpecificSQLGenerator.countLastExecutedQueryResult("SELECT 1"));
    }

    @ParameterizedTest
    @EnumSource(DatabaseType.class)
    public void testEveryDialectHasJdbcTypeMapping(DatabaseType dialect) {
        for (JdbcJavaType type : JdbcJavaType.values()) {
            Assertions.assertNotNull(type.getJdbcName(dialect), type + " has no mapping for " + dialect);
        }
    }
}
