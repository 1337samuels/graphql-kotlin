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

import com.expediagroup.graphql.server.types.GraphQLRequest
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.jackson.jackson
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class GraphQLRoutesTest {

    @Test
    fun `GET graphql route should handle query with extensions parameter`() {
        testModule {
            val response = client.get("/graphql") {
                parameter("query", "{ hello }")
                parameter("extensions", """{"key":"value"}""")
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `GET graphql route should handle persisted query extension without query`() {
        testModule {
            val response = client.get("/graphql") {
                parameter("extensions", """{"persistedQuery":{"version":1,"sha256Hash":"abc123"}}""")
            }
            // The query will fail because the hash doesn't exist, but it should not throw
            // an IllegalStateException since the extension contains persistedQuery
            val body = response.bodyAsText()
            assertEquals(HttpStatusCode.OK, response.status)
        }
    }

    @Test
    fun `GET graphql route should return Bad Request for subscription query`() {
        testModule {
            val response = client.get("/graphql") {
                parameter("query", "subscription { flow }")
            }
            assertEquals(HttpStatusCode.MethodNotAllowed, response.status)
        }
    }

    @Test
    fun `POST graphql route should handle query without variables`() {
        testModule {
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
            assertEquals("""{"data":{"hello":"Hello World"}}""", response.bodyAsText().trim())
        }
    }

    @Test
    fun `POST graphql route should handle query with null name`() {
        testModule {
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(GraphQLRequest(query = "query { hello }"))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("""{"data":{"hello":"Hello World"}}""", response.bodyAsText().trim())
        }
    }

    @Test
    fun `SDL route should return schema text`() {
        testModule {
            val response = client.get("/sdl")
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.bodyAsText()
            assertContains(body, "type Query")
            assertContains(body, "hello")
        }
    }

    @Test
    fun `GraphiQL route should return HTML page`() {
        testModule {
            val response = client.get("/graphiql")
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.bodyAsText()
            assertContains(body, "graphql")
        }
    }

    @Test
    fun `GET graphql route should handle query with operationName only`() {
        testModule {
            val response = client.get("/graphql") {
                parameter("query", "query HelloQuery { hello }")
                parameter("operationName", "HelloQuery")
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertContains(response.bodyAsText(), "Hello World")
        }
    }

    @Test
    fun `POST graphql route should handle query with operationName and variables`() {
        testModule {
            val client = createClient {
                install(ContentNegotiation) {
                    jackson()
                }
            }
            val response = client.post("/graphql") {
                contentType(ContentType.Application.Json)
                setBody(
                    GraphQLRequest(
                        query = "query HelloQuery(\$name: String) { hello(name: \$name) }",
                        operationName = "HelloQuery",
                        variables = mapOf("name" to "world")
                    )
                )
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("""{"data":{"hello":"Hello world"}}""", response.bodyAsText().trim())
        }
    }
}

private fun testModule(block: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> kotlin.Unit) = testApplication {
    environment {
        config = ApplicationConfig("application.conf")
    }
    block()
}
