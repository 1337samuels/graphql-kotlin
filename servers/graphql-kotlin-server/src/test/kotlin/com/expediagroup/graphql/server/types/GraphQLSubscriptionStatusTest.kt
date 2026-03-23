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

package com.expediagroup.graphql.server.types

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class GraphQLSubscriptionStatusTest {

    @Test
    fun `SERVER_ERROR has correct code and reason`() {
        // Arrange & Act
        val status = GraphQLSubscriptionStatus.SERVER_ERROR

        // Assert
        assertEquals(1011, status.code)
        assertEquals("", status.reason)
    }

    @Test
    fun `INVALID_MESSAGE has correct code and reason`() {
        // Arrange & Act
        val status = GraphQLSubscriptionStatus.INVALID_MESSAGE

        // Assert
        assertEquals(4400, status.code)
        assertEquals("Invalid operation", status.reason)
    }

    @Test
    fun `UNAUTHORIZED has correct code and reason`() {
        // Arrange & Act
        val status = GraphQLSubscriptionStatus.UNAUTHORIZED

        // Assert
        assertEquals(4401, status.code)
        assertEquals("Unauthorized", status.reason)
    }

    @Test
    fun `FORBIDDEN has correct code and reason`() {
        // Arrange & Act
        val status = GraphQLSubscriptionStatus.FORBIDDEN

        // Assert
        assertEquals(4403, status.code)
        assertEquals("Forbidden", status.reason)
    }

    @Test
    fun `CONNECTION_INIT_TIMEOUT has correct code and reason`() {
        // Arrange & Act
        val status = GraphQLSubscriptionStatus.CONNECTION_INIT_TIMEOUT

        // Assert
        assertEquals(4408, status.code)
        assertEquals("Connection initialisation timeout", status.reason)
    }

    @Test
    fun `TOO_MANY_REQUESTS has correct code and reason`() {
        // Arrange & Act
        val status = GraphQLSubscriptionStatus.TOO_MANY_REQUESTS

        // Assert
        assertEquals(4429, status.code)
        assertEquals("Too many initialisation requests", status.reason)
    }

    @Test
    fun `conflict generates correct status for given id`() {
        // Arrange
        val subscriberId = "test-sub-123"

        // Act
        val status = GraphQLSubscriptionStatus.conflict(subscriberId)

        // Assert
        assertEquals(4409, status.code)
        assertEquals("Subscriber for test-sub-123 already exists", status.reason)
    }

    @Test
    fun `conflict with empty id`() {
        // Arrange & Act
        val status = GraphQLSubscriptionStatus.conflict("")

        // Assert
        assertEquals(4409, status.code)
        assertEquals("Subscriber for  already exists", status.reason)
    }

    @Test
    fun `custom status can be created`() {
        // Arrange & Act
        val status = GraphQLSubscriptionStatus(5000, "Custom error")

        // Assert
        assertEquals(5000, status.code)
        assertEquals("Custom error", status.reason)
    }
}
