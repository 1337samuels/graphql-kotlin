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
import kotlin.test.assertTrue

class GraphQLSubscriptionMessageDeserializerTest {
    private val mapper = jacksonObjectMapper()

    @Test
    fun `deserialize connection_init message`() {
        // Arrange
        val json = """{"type":"connection_init"}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageConnectionInit)
        assertEquals(GRAPHQL_WS_CONNECTION_INIT, message.type)
    }

    @Test
    fun `deserialize connection_init message with payload`() {
        // Arrange
        val json = """{"type":"connection_init","payload":{"token":"abc"}}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageConnectionInit)
        assertNotNull(message.payload)
    }

    @Test
    fun `deserialize connection_ack message`() {
        // Arrange
        val json = """{"type":"connection_ack"}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageConnectionAck)
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, message.type)
    }

    @Test
    fun `deserialize ping message`() {
        // Arrange
        val json = """{"type":"ping"}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessagePing)
        assertEquals(GRAPHQL_WS_PING, message.type)
    }

    @Test
    fun `deserialize pong message`() {
        // Arrange
        val json = """{"type":"pong"}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessagePong)
        assertEquals(GRAPHQL_WS_PONG, message.type)
    }

    @Test
    fun `deserialize subscribe message`() {
        // Arrange
        val json = """{"type":"subscribe","id":"1","payload":{"query":"subscription { counter }"}}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageSubscribe)
        assertEquals("1", message.id)
        assertEquals("subscription { counter }", message.payload.query)
    }

    @Test
    fun `deserialize next message`() {
        // Arrange
        val json = """{"type":"next","id":"1","payload":{"data":{"counter":1}}}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageNext)
        assertEquals("1", message.id)
        assertNotNull(message.payload)
    }

    @Test
    fun `deserialize error message`() {
        // Arrange
        val json = """{"type":"error","id":"1","payload":[{"message":"test error"}]}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageError)
        assertEquals("1", message.id)
        assertEquals(1, message.payload.size)
        assertEquals("test error", message.payload[0].message)
    }

    @Test
    fun `deserialize complete message`() {
        // Arrange
        val json = """{"type":"complete","id":"1"}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageComplete)
        assertEquals("1", message.id)
    }

    @Test
    fun `deserialize unknown message type falls back to invalid`() {
        // Arrange
        val json = """{"type":"unknown_type","id":"1"}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageInvalid)
    }

    @Test
    fun `deserialize message without type falls back to invalid`() {
        // Arrange
        val json = """{"id":"1","payload":"something"}"""

        // Act
        val message = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(message is SubscriptionMessageInvalid)
    }

    @Test
    fun `serialize and deserialize connection_init round trip`() {
        // Arrange
        val original = SubscriptionMessageConnectionInit(payload = mapOf("auth" to "token"))

        // Act
        val json = mapper.writeValueAsString(original)
        val deserialized = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(deserialized is SubscriptionMessageConnectionInit)
        assertEquals(GRAPHQL_WS_CONNECTION_INIT, deserialized.type)
    }

    @Test
    fun `serialize and deserialize ping-pong round trip`() {
        // Arrange
        val ping = SubscriptionMessagePing()

        // Act
        val json = mapper.writeValueAsString(ping)
        val deserialized = mapper.readValue<GraphQLSubscriptionMessage>(json)

        // Assert
        assertTrue(deserialized is SubscriptionMessagePing)
    }
}
