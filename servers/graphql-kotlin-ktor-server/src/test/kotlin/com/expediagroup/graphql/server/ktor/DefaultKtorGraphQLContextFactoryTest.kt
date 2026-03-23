/*
 * Copyright 2024 Expedia, Inc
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

package com.expediagroup.graphql.server.ktor

import com.apollographql.federation.graphqljava.tracing.FederatedTracingInstrumentation.FEDERATED_TRACING_HEADER_NAME
import io.ktor.server.request.ApplicationRequest
import io.ktor.server.request.header
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

@ExperimentalCoroutinesApi
class DefaultKtorGraphQLContextFactoryTest {

    private val factory = DefaultKtorGraphQLContextFactory()

    @BeforeEach
    fun setUp() {
        mockkStatic("io.ktor.server.request.ApplicationRequestPropertiesKt")
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic("io.ktor.server.request.ApplicationRequestPropertiesKt")
    }

    @Test
    fun `generateContext should include tracing header when present`() = runTest {
        // Arrange
        val expectedHeaderValue = "ftv1"
        val request = mockk<ApplicationRequest>()
        every { request.header(FEDERATED_TRACING_HEADER_NAME) } returns expectedHeaderValue

        // Act
        val context = factory.generateContext(request)

        // Assert
        assertNotNull(context)
        assertEquals(expectedHeaderValue, context.get<String>(FEDERATED_TRACING_HEADER_NAME))
    }

    @Test
    fun `generateContext should return empty context when tracing header is absent`() = runTest {
        // Arrange
        val request = mockk<ApplicationRequest>()
        every { request.header(FEDERATED_TRACING_HEADER_NAME) } returns null

        // Act
        val context = factory.generateContext(request)

        // Assert
        assertNotNull(context)
        assertFalse(context.hasKey(FEDERATED_TRACING_HEADER_NAME))
    }

    @Test
    fun `generateContext should handle empty tracing header value`() = runTest {
        // Arrange
        val request = mockk<ApplicationRequest>()
        every { request.header(FEDERATED_TRACING_HEADER_NAME) } returns ""

        // Act
        val context = factory.generateContext(request)

        // Assert
        assertNotNull(context)
        assertEquals("", context.get<String>(FEDERATED_TRACING_HEADER_NAME))
    }
}
