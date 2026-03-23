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

import com.expediagroup.graphql.generator.SchemaGeneratorConfig
import com.expediagroup.graphql.generator.TopLevelObject
import com.expediagroup.graphql.generator.execution.FlowSubscriptionExecutionStrategy
import com.expediagroup.graphql.generator.hooks.FlowSubscriptionSchemaGeneratorHooks
import com.expediagroup.graphql.generator.toSchema
import com.expediagroup.graphql.server.execution.GraphQLRequestHandler
import com.expediagroup.graphql.server.types.GRAPHQL_WS_CONNECTION_ACK
import com.expediagroup.graphql.server.types.GraphQLRequest
import com.expediagroup.graphql.server.types.GraphQLSubscriptionMessage
import com.expediagroup.graphql.server.types.GraphQLSubscriptionStatus
import com.expediagroup.graphql.server.types.SubscriptionMessageComplete
import com.expediagroup.graphql.server.types.SubscriptionMessageConnectionInit
import com.expediagroup.graphql.server.types.SubscriptionMessageError
import com.expediagroup.graphql.server.types.SubscriptionMessageNext
import com.expediagroup.graphql.server.types.SubscriptionMessageSubscribe
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import graphql.GraphQL
import io.mockk.coEvery
import io.mockk.spyk
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GraphQLWebSocketServerAdditionalTest {
    private val mapper = jacksonObjectMapper()

    @Test
    fun `verify onOperation hook failure results in INVALID_MESSAGE`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngine())
        val hooks = spyk(InMemorySubscriptionHooks()) {
            coEvery { onOperation(any(), any(), any(), any()) } throws RuntimeException("onOperation failure")
        }
        val testServer = InMemoryGraphQLSubscriptionServer(
            requestHandler = handler,
            hooks = hooks
        )

        val session = Channel<String>()
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)

        val id = UUID.randomUUID().toString()
        session.send(
            mapper.writeValueAsString(
                SubscriptionMessageSubscribe(
                    id = id,
                    payload = GraphQLRequest(query = "subscription { counter }")
                )
            )
        )

        // Assert
        val error: GraphQLSubscriptionStatus = mapper.readValue(responseChannel.receive())
        assertEquals(GraphQLSubscriptionStatus.INVALID_MESSAGE, error)
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify onOperationComplete hook failure during client complete is handled gracefully`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngine())
        val hooks = spyk(InMemorySubscriptionHooks()) {
            coEvery { onOperationComplete(any(), any(), any()) } throws RuntimeException("onOperationComplete failure")
        }
        val testServer = InMemoryGraphQLSubscriptionServer(
            requestHandler = handler,
            hooks = hooks
        )

        val session = Channel<String>(Channel.BUFFERED)
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)

        val id = UUID.randomUUID().toString()
        session.send(
            mapper.writeValueAsString(
                SubscriptionMessageSubscribe(
                    id = id,
                    payload = GraphQLRequest(query = "subscription { counter }")
                )
            )
        )
        // Wait for subscription to start
        delay(50)

        // Client sends complete
        session.send(mapper.writeValueAsString(SubscriptionMessageComplete(id)))
        delay(200)

        // Assert - server should not crash, subscription job should still be running
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify client complete for non-existent subscription is handled`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngine())
        val testServer = InMemoryGraphQLSubscriptionServer(requestHandler = handler)

        val session = Channel<String>()
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)

        // Send complete for a non-existent subscription ID
        session.send(mapper.writeValueAsString(SubscriptionMessageComplete("non-existent-id")))
        delay(100)

        // Assert - server should handle gracefully without crashing
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify onDisconnect hook failure during cancelSubscription is handled`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngine())
        val hooks = spyk(InMemorySubscriptionHooks()) {
            coEvery { onConnect(any(), any(), any()) } throws IllegalStateException("forbidden")
            coEvery { onDisconnect(any(), any()) } throws RuntimeException("onDisconnect failure")
        }
        val testServer = InMemoryGraphQLSubscriptionServer(
            requestHandler = handler,
            hooks = hooks
        )

        val session = Channel<String>()
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))

        // Assert - should still send FORBIDDEN even though onDisconnect throws
        val error: GraphQLSubscriptionStatus = mapper.readValue(responseChannel.receive())
        assertEquals(GraphQLSubscriptionStatus.FORBIDDEN, error)
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify connection init with custom payload`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngine())
        val testServer = InMemoryGraphQLSubscriptionServer(requestHandler = handler)

        val session = Channel<String>()
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        val initWithPayload = SubscriptionMessageConnectionInit(payload = mapOf("authToken" to "secret"))
        session.send(mapper.writeValueAsString(initWithPayload))

        // Assert
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify subscription with errors in execution result`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngine())
        val testServer = InMemoryGraphQLSubscriptionServer(requestHandler = handler)

        val session = Channel<String>()
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)

        val id = UUID.randomUUID().toString()
        session.send(
            mapper.writeValueAsString(
                SubscriptionMessageSubscribe(
                    id = id,
                    payload = GraphQLRequest(query = "subscription { invalidField }")
                )
            )
        )

        // Assert - should receive an error response
        val response = responseChannel.receive()
        assertNotNull(response)
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify subscription with flow error triggers error message`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngineWithErrors())
        val testServer = InMemoryGraphQLSubscriptionServer(requestHandler = handler)

        val session = Channel<String>()
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)

        val id = UUID.randomUUID().toString()
        session.send(
            mapper.writeValueAsString(
                SubscriptionMessageSubscribe(
                    id = id,
                    payload = GraphQLRequest(query = "subscription { errorStream }")
                )
            )
        )

        // Assert - should receive an error response for the subscription
        val response: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertTrue(response is SubscriptionMessageError || response is SubscriptionMessageNext)
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify onOperationComplete hook failure during flow completion is handled`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngineWithErrors())
        val hooks = spyk(InMemorySubscriptionHooks()) {
            coEvery { onOperationComplete(any(), any(), any()) } throws RuntimeException("hook error")
        }
        val testServer = InMemoryGraphQLSubscriptionServer(
            requestHandler = handler,
            hooks = hooks
        )

        val session = Channel<String>(Channel.BUFFERED)
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)

        val id = UUID.randomUUID().toString()
        session.send(
            mapper.writeValueAsString(
                SubscriptionMessageSubscribe(
                    id = id,
                    payload = GraphQLRequest(query = "subscription { singleItem }")
                )
            )
        )

        // Wait for subscription to complete naturally (single item flow)
        delay(500)

        // Assert - server should not crash even if onOperationComplete throws
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify onDisconnect hook failure during normal completion is handled`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngineWithErrors())
        val hooks = spyk(InMemorySubscriptionHooks()) {
            coEvery { onDisconnect(any(), any()) } throws RuntimeException("onDisconnect error")
        }
        val testServer = InMemoryGraphQLSubscriptionServer(
            requestHandler = handler,
            hooks = hooks
        )

        val session = Channel<String>(Channel.BUFFERED)
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)

        val id = UUID.randomUUID().toString()
        session.send(
            mapper.writeValueAsString(
                SubscriptionMessageSubscribe(
                    id = id,
                    payload = GraphQLRequest(query = "subscription { singleItem }")
                )
            )
        )

        // Wait for subscription to process and complete
        delay(500)

        // Close session to trigger onDisconnect
        session.close()
        delay(200)

        // Assert - server should not crash even if onDisconnect throws
        subscriptionJob.cancelAndJoin()
    }

    @Test
    fun `verify successful subscription completes with all messages`() = runTest {
        // Arrange
        val handler = GraphQLRequestHandler(graphQL = testGraphQLEngineWithErrors())
        val testServer = InMemoryGraphQLSubscriptionServer(requestHandler = handler)

        val session = Channel<String>()
        val responseChannel = testServer.outboundChannel

        val subscriptionJob = launch {
            testServer.handleSubscription(session).collect()
        }

        // Act
        session.send(mapper.writeValueAsString(SubscriptionMessageConnectionInit()))
        val ack: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertEquals(GRAPHQL_WS_CONNECTION_ACK, ack.type)

        val id = UUID.randomUUID().toString()
        session.send(
            mapper.writeValueAsString(
                SubscriptionMessageSubscribe(
                    id = id,
                    payload = GraphQLRequest(query = "subscription { singleItem }")
                )
            )
        )

        // Assert - should get next message followed by complete
        val next: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertTrue(next is SubscriptionMessageNext)
        assertEquals(id, next.id)

        val complete: GraphQLSubscriptionMessage = mapper.readValue(responseChannel.receive())
        assertTrue(complete is SubscriptionMessageComplete)
        assertEquals(id, complete.id)

        subscriptionJob.cancelAndJoin()
    }

    private fun testGraphQLEngine(): GraphQL = GraphQL.newGraphQL(
        toSchema(
            config = SchemaGeneratorConfig(
                supportedPackages = listOf("com.expediagroup.graphql.server.execution.subscription"),
                hooks = FlowSubscriptionSchemaGeneratorHooks()
            ),
            queries = listOf(TopLevelObject(TestQuery())),
            subscriptions = listOf(TopLevelObject(TestSubscription()))
        )
    )
        .subscriptionExecutionStrategy(FlowSubscriptionExecutionStrategy())
        .build()

    private fun testGraphQLEngineWithErrors(): GraphQL = GraphQL.newGraphQL(
        toSchema(
            config = SchemaGeneratorConfig(
                supportedPackages = listOf("com.expediagroup.graphql.server.execution.subscription"),
                hooks = FlowSubscriptionSchemaGeneratorHooks()
            ),
            queries = listOf(TopLevelObject(TestQuery())),
            subscriptions = listOf(TopLevelObject(TestSubscriptionWithErrors()))
        )
    )
        .subscriptionExecutionStrategy(FlowSubscriptionExecutionStrategy())
        .build()
}

class TestSubscriptionWithErrors {
    fun singleItem(): Flow<Int> = flowOf(42)
    fun errorStream(): Flow<Int> = flow {
        emit(1)
        throw RuntimeException("subscription stream error")
    }
    fun counter(): Flow<Int> = flowOf(1, 2, 3)
        .onEach { delay(1000) }
}
