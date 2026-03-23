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

class GraphQLServerRequestDeserializerTest {
    private val mapper = jacksonObjectMapper()

    @Test
    fun `deserialize single request`() {
        // Arrange
        val json = """{"query":"{ hello }"}"""

        // Act
        val request = mapper.readValue<GraphQLServerRequest>(json)

        // Assert
        assertTrue(request is GraphQLRequest)
        assertEquals("{ hello }", request.query)
    }

    @Test
    fun `deserialize single request with all fields`() {
        // Arrange
        val json = """{"query":"query Hello(${'$'}name: String!) { hello(name: ${'$'}name) }","operationName":"Hello","variables":{"name":"World"},"extensions":{"key":"value"}}"""

        // Act
        val request = mapper.readValue<GraphQLServerRequest>(json)

        // Assert
        assertTrue(request is GraphQLRequest)
        assertEquals("Hello", request.operationName)
        assertNotNull(request.variables) { vars ->
            assertEquals("World", vars["name"])
        }
        assertNotNull(request.extensions) { exts ->
            assertEquals("value", exts["key"])
        }
    }

    @Test
    fun `deserialize batch request`() {
        // Arrange
        val json = """[{"query":"{ hello }"},{"query":"{ world }"}]"""

        // Act
        val request = mapper.readValue<GraphQLServerRequest>(json)

        // Assert
        assertTrue(request is GraphQLBatchRequest)
        assertEquals(2, request.requests.size)
        assertEquals("{ hello }", request.requests[0].query)
        assertEquals("{ world }", request.requests[1].query)
    }

    @Test
    fun `deserialize single request with null optional fields`() {
        // Arrange
        val json = """{"query":"{ hello }","operationName":null,"variables":null,"extensions":null}"""

        // Act
        val request = mapper.readValue<GraphQLServerRequest>(json)

        // Assert
        assertTrue(request is GraphQLRequest)
        assertEquals("{ hello }", request.query)
        assertNull(request.operationName)
        assertNull(request.variables)
        assertNull(request.extensions)
    }

    @Test
    fun `deserialize empty batch request`() {
        // Arrange
        val json = """[]"""

        // Act
        val request = mapper.readValue<GraphQLServerRequest>(json)

        // Assert
        assertTrue(request is GraphQLBatchRequest)
        assertEquals(0, request.requests.size)
    }

    @Test
    fun `serialize single request excludes null fields`() {
        // Arrange
        val request = GraphQLRequest(query = "{ hello }")

        // Act
        val json = mapper.writeValueAsString(request)

        // Assert
        assertTrue(json.contains("query"))
        assertTrue(!json.contains("operationName"))
        assertTrue(!json.contains("variables"))
        assertTrue(!json.contains("extensions"))
    }

    @Test
    fun `GraphQLBatchRequest vararg constructor`() {
        // Arrange
        val req1 = GraphQLRequest(query = "{ hello }")
        val req2 = GraphQLRequest(query = "{ world }")

        // Act
        val batchRequest = GraphQLBatchRequest(req1, req2)

        // Assert
        assertEquals(2, batchRequest.requests.size)
        assertEquals("{ hello }", batchRequest.requests[0].query)
        assertEquals("{ world }", batchRequest.requests[1].query)
    }
}
