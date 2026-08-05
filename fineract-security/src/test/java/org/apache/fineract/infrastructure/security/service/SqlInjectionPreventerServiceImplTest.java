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
package org.apache.fineract.infrastructure.security.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.apache.fineract.infrastructure.core.service.database.DatabaseType;
import org.apache.fineract.infrastructure.core.service.database.DatabaseTypeResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SqlInjectionPreventerServiceImplTest {

    @Mock
    private DatabaseTypeResolver databaseTypeResolver;

    private SqlInjectionPreventerServiceImpl underTest;

    @BeforeEach
    public void setUp() {
        underTest = new SqlInjectionPreventerServiceImpl(databaseTypeResolver);
    }

    private void mockDialect(DatabaseType dialect) {
        Mockito.when(databaseTypeResolver.databaseType()).thenReturn(dialect);
        Mockito.when(databaseTypeResolver.isMySQL()).thenReturn(dialect.isMySql());
        Mockito.when(databaseTypeResolver.isPostgreSQL()).thenReturn(dialect.isPostgres());
        Mockito.when(databaseTypeResolver.isOracle()).thenReturn(dialect.isOracle());
    }

    @Test
    public void testOracleEncodeSqlDoublesSingleQuotes() {
        mockDialect(DatabaseType.ORACLE);
        assertEquals("O''Brien", underTest.encodeSql("O'Brien"));
        // a backslash has no special meaning in an Oracle literal and must not be doubled
        assertEquals("back\\slash", underTest.encodeSql("back\\slash"));
        assertEquals("NULL", underTest.encodeSql(null));
    }

    @Test
    public void testMySqlEncodeSqlIsUnchanged() {
        mockDialect(DatabaseType.MYSQL);
        assertEquals("O\\'Brien", underTest.encodeSql("O'Brien"));
    }

    @Test
    public void testQuoteIdentifierPerDialect() {
        mockDialect(DatabaseType.MYSQL);
        assertEquals("`m_savings_account`", underTest.quoteIdentifier("m_savings_account"));
        mockDialect(DatabaseType.POSTGRESQL);
        assertEquals("\"m_savings_account\"", underTest.quoteIdentifier("m_savings_account"));
        mockDialect(DatabaseType.ORACLE);
        assertEquals("\"m_savings_account\"", underTest.quoteIdentifier("m_savings_account"));
    }
}
