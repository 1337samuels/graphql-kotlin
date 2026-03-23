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

import com.expediagroup.graphql.generator.federation.FederatedSchemaGeneratorHooks
import com.expediagroup.graphql.server.operations.Query
import com.expediagroup.graphql.server.operations.Subscription
import com.expediagroup.graphql.server.types.GraphQLRequest
import graphql.schema.GraphQLSchema
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.jackson.jackson
import io.ktor.server.application.install
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.flowOf
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class GraphQLPluginAdvancedTest {

    class AdvancedTestQuery : Query {
        fun hello(name: String? = null): String = if (name == null) {
            "Hello World"
        } else {
            "Hello $name"
        }
    }

    class AdvancedTestSubscription : Subscription {
        fun counter() = flowOf(1, 2, 3)
    }

    @Test
    fun `plugin should configure batching when enabled`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                    engine {
                        batching {
                            enabled = true
                            strategy = GraphQLConfiguration.BatchingStrategy.SYNC_EXHAUSTION
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `plugin should configure APQ when enabled`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                    engine {
                        automaticPersistedQueries {
                            enabled = true
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `plugin should configure introspection when disabled`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                    engine {
                        introspection {
                            enabled = false
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `plugin should support typeHierarchy for non-federated schema`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                        typeHierarchy = mapOf(
                            AdvancedTestQuery::class to emptyList()
                        )
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `plugin should configure custom executionIdProvider`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                    engine {
                        executionIdProvider = graphql.execution.ExecutionIdProvider { _, _, _ ->
                            graphql.execution.ExecutionId.from("test-id")
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `plugin should expose schema and engine properties`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                val graphql = install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                        subscriptions = listOf(AdvancedTestSubscription())
                    }
                }
                assertNotNull(graphql.schema)
                assertNotNull(graphql.engine)
                assertNotNull(graphql.server)
                assertIs<GraphQLSchema>(graphql.schema)
            }
        }
    }

    @Test
    fun `plugin should configure federated schema with tracing`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                        hooks = FederatedSchemaGeneratorHooks(emptyList())
                        federation {
                            enabled = true
                            tracing {
                                enabled = true
                                debug = false
                            }
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
        }
    }

    @Test
    fun `plugin should configure federated schema with tracing disabled`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                        hooks = FederatedSchemaGeneratorHooks(emptyList())
                        federation {
                            enabled = true
                            tracing {
                                enabled = false
                            }
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
        }
    }

    @Test
    fun `plugin should configure federated schema with typeHierarchy`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                        hooks = FederatedSchemaGeneratorHooks(emptyList())
                        typeHierarchy = mapOf(
                            AdvancedTestQuery::class to emptyList()
                        )
                        federation {
                            enabled = true
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
        }
    }

    @Test
    fun `GET route with custom endpoint should work`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLGetRoute("custom-graphql")
                }
            }
            val response = client.get("/custom-graphql") {
                parameter("query", "{ hello }")
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `POST route with streaming disabled should work`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute(streamingResponse = false)
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `SDL route with custom endpoint should work`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLSDLRoute("custom-sdl")
                }
            }
            val response = client.get("/custom-sdl")
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "type Query")
        }
    }

    @Test
    fun `GraphiQL route with custom endpoints should work`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphiQLRoute(
                        endpoint = "custom-graphiql",
                        graphQLEndpoint = "custom-graphql",
                        subscriptionsEndpoint = "custom-subscriptions"
                    )
                }
            }
            val response = client.get("/custom-graphiql")
            assertEquals(HttpStatusCode.OK, response.status)
            val html = response.bodyAsText()
            assertContains(html, "custom-graphql")
            assertContains(html, "custom-subscriptions")
        }
    }

    @Test
    fun `subscriptions route with custom endpoint should work`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                        subscriptions = listOf(AdvancedTestSubscription())
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLSubscriptionsRoute("custom-subscriptions")
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
                install(WebSockets)
            }

            client.webSocket({
                url("/custom-subscriptions")
                headers[HttpHeaders.SecWebSocketProtocol] = "graphql-transport-ws"
            }) {
                outgoing.send(Frame.Text("""{"type": "connection_init"}"""))
                val ack = incoming.receive()
                assertIs<Frame.Text>(ack)
                assertEquals("""{"type":"connection_ack"}""", ack.readText())
            }
        }
    }

    @Test
    fun `server configuration should support custom jackson configuration`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                    server {
                        jacksonConfiguration = {
                            // Custom configuration
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
        }
    }

    @Test
    fun `plugin should support custom subscription configuration`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                        subscriptions = listOf(AdvancedTestSubscription())
                    }
                    server {
                        subscriptions {
                            connectionInitTimeout = 5_000
                        }
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLSubscriptionsRoute()
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
                install(WebSockets)
            }

            client.webSocket({
                url("/subscriptions")
                headers[HttpHeaders.SecWebSocketProtocol] = "graphql-transport-ws"
            }) {
                outgoing.send(Frame.Text("""{"type": "connection_init"}"""))
                val ack = incoming.receive()
                assertIs<Frame.Text>(ack)
                assertEquals("""{"type":"connection_ack"}""", ack.readText())

                outgoing.send(Frame.Text("""{"type": "subscribe", "id": "1", "payload": { "query": "subscription { counter }" }}"""))
                assertEquals("""{"id":"1","payload":{"data":{"counter":1}},"type":"next"}""", (incoming.receive() as? Frame.Text)?.readText())
                assertEquals("""{"id":"1","payload":{"data":{"counter":2}},"type":"next"}""", (incoming.receive() as? Frame.Text)?.readText())
                assertEquals("""{"id":"1","payload":{"data":{"counter":3}},"type":"next"}""", (incoming.receive() as? Frame.Text)?.readText())
                assertEquals("""{"id":"1","type":"complete"}""", (incoming.receive() as? Frame.Text)?.readText())
            }
        }
    }

    @Test
    fun `POST route with custom endpoint should work`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLPostRoute("custom-graphql")
                }
            }
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/custom-graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "{ hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `GET route should return Bad Request when no query provided`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLGetRoute()
                }
            }
            val response = client.get("/graphql")
            assertEquals(HttpStatusCode.BadRequest, response.status)
        }
    }

    @Test
    fun `GET route should return Method Not Allowed for subscription query`() {
        testApplication {
            application {
                install(StatusPages) {
                    defaultGraphQLStatusPages()
                }
                install(GraphQL) {
                    schema {
                        packages = listOf("com.expediagroup.graphql.server.ktor")
                        queries = listOf(AdvancedTestQuery())
                        subscriptions = listOf(AdvancedTestSubscription())
                    }
                }
                install(io.ktor.server.websocket.WebSockets)
                routing {
                    graphQLGetRoute()
                }
            }
            val response = client.get("/graphql") {
                parameter("query", "subscription { counter }")
            }
            assertEquals(HttpStatusCode.MethodNotAllowed, response.status)
        }
    }
}
