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

import com.expediagroup.graphql.generator.extensions.toGraphQLContext
import com.expediagroup.graphql.server.types.GraphQLRequest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class GraphQLSubscriptionHooksTest {

    private class TestSession

    private val hooks = object : GraphQLSubscriptionHooks<TestSession> {}

    @Test
    fun `onConnect returns the same graphQLContext by default`() {
        // Arrange
        val session = TestSession()
        val context = mapOf("key" to "value").toGraphQLContext()

        // Act
        val result = hooks.onConnect(connectionParams = null, session = session, graphQLContext = context)

        // Assert
        assertEquals(context, result)
    }

    @Test
    fun `onConnect with non-null connectionParams returns context unchanged`() {
        // Arrange
        val session = TestSession()
        val context = emptyMap<Any, Any>().toGraphQLContext()
        val connectionParams = mapOf("token" to "abc123")

        // Act
        val result = hooks.onConnect(connectionParams = connectionParams, session = session, graphQLContext = context)

        // Assert
        assertEquals(context, result)
    }

    @Test
    fun `onOperation does nothing by default`() {
        // Arrange
        val session = TestSession()
        val context = emptyMap<Any, Any>().toGraphQLContext()
        val request = GraphQLRequest(query = "subscription { counter }")

        // Act & Assert - should not throw
        hooks.onOperation(operationId = "op-1", payload = request, session = session, graphQLContext = context)
    }

    @Test
    fun `onOperationComplete does nothing by default`() {
        // Arrange
        val session = TestSession()
        val context = emptyMap<Any, Any>().toGraphQLContext()

        // Act & Assert - should not throw
        hooks.onOperationComplete(operationId = "op-1", session = session, graphQLContext = context)
    }

    @Test
    fun `onOperationComplete with null context does nothing by default`() {
        // Arrange
        val session = TestSession()

        // Act & Assert - should not throw
        hooks.onOperationComplete(operationId = "op-1", session = session, graphQLContext = null)
    }

    @Test
    fun `onDisconnect does nothing by default`() {
        // Arrange
        val session = TestSession()
        val context = emptyMap<Any, Any>().toGraphQLContext()

        // Act & Assert - should not throw
        hooks.onDisconnect(session = session, graphQLContext = context)
    }

    @Test
    fun `onDisconnect with null context does nothing by default`() {
        // Arrange
        val session = TestSession()

        // Act & Assert - should not throw
        hooks.onDisconnect(session = session, graphQLContext = null)
    }
}
