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

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GraphQLServerResponseDeserializerTest {
    private val mapper = jacksonObjectMapper()

    @Test
    fun `deserialize single response`() {
        // Arrange
        val json = """{"data":{"hello":"world"}}"""

        // Act
        val response = mapper.readValue<GraphQLServerResponse>(json)

        // Assert
        assertTrue(response is GraphQLResponse<*>)
        assertNotNull(response.data)
    }

    @Test
    fun `deserialize single response with errors`() {
        // Arrange
        val json = """{"data":null,"errors":[{"message":"some error"}]}"""

        // Act
        val response = mapper.readValue<GraphQLServerResponse>(json)

        // Assert
        assertTrue(response is GraphQLResponse<*>)
        assertNull(response.data)
        assertNotNull(response.errors) { errors ->
            assertEquals(1, errors.size)
            assertEquals("some error", errors[0].message)
        }
    }

    @Test
    fun `deserialize batch response`() {
        // Arrange
        val json = """[{"data":{"hello":"world"}},{"data":{"foo":"bar"}}]"""

        // Act
        val response = mapper.readValue<GraphQLServerResponse>(json)

        // Assert
        assertTrue(response is GraphQLBatchResponse)
        assertEquals(2, response.responses.size)
    }

    @Test
    fun `deserialize single response with extensions`() {
        // Arrange
        val json = """{"data":{"hello":"world"},"extensions":{"tracing":true}}"""

        // Act
        val response = mapper.readValue<GraphQLServerResponse>(json)

        // Assert
        assertTrue(response is GraphQLResponse<*>)
        assertNotNull(response.extensions)
    }

    @Test
    fun `serialize single response excludes null fields`() {
        // Arrange
        val response = GraphQLResponse(data = mapOf("hello" to "world"))

        // Act
        val json = mapper.writeValueAsString(response)

        // Assert
        assertTrue(json.contains("data"))
        assertTrue(!json.contains("errors"))
        assertTrue(!json.contains("extensions"))
    }

    @Test
    fun `deserialize empty batch response`() {
        // Arrange
        val json = """[]"""

        // Act
        val response = mapper.readValue<GraphQLServerResponse>(json)

        // Assert
        assertTrue(response is GraphQLBatchResponse)
        assertEquals(0, response.responses.size)
    }
}
