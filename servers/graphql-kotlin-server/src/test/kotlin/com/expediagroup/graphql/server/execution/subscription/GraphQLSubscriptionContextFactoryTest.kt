/*
 * Copyright 2025 Expedia, Inc
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.expediagroup.graphql.server.execution.subscription

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.test.assertNotNull

class GraphQLSubscriptionContextFactoryTest {

    private class TestSession

    private val factory = object : GraphQLSubscriptionContextFactory<TestSession> {}

    @Test
    fun `generateContext returns empty context by default`() = runBlocking {
        // Arrange
        val session = TestSession()

        // Act
        val context = factory.generateContext(session, null)

        // Assert
        assertNotNull(context)
    }

    @Test
    fun `generateContext with non-null params returns empty context by default`() = runBlocking {
        // Arrange
        val session = TestSession()
        val params = mapOf("token" to "abc")

        // Act
        val context = factory.generateContext(session, params)

        // Assert
        assertNotNull(context)
    }
}
