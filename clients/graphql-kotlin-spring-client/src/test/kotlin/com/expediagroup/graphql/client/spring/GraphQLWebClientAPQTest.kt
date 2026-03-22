/*
 * Copyright 2023 Expedia, Inc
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

package com.expediagroup.graphql.client.spring

import com.expediagroup.graphql.client.jackson.GraphQLClientJacksonSerializer
import com.expediagroup.graphql.client.jackson.types.JacksonGraphQLError
import com.expediagroup.graphql.client.jackson.types.JacksonGraphQLResponse
import com.expediagroup.graphql.client.serialization.GraphQLClientKotlinxSerializer
import com.expediagroup.graphql.client.serialization.types.KotlinxGraphQLError
import com.expediagroup.graphql.client.serialization.types.KotlinxGraphQLResponse
import com.expediagroup.graphql.client.types.AutomaticPersistedQueriesSettings
import com.expediagroup.graphql.client.types.GraphQLClientRequest
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock
import com.github.tomakehurst.wiremock.core.WireMockConfiguration
import com.github.tomakehurst.wiremock.matching.EqualToPattern
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.web.reactive.function.client.WebClientResponseException
import kotlin.reflect.KClass
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GraphQLWebClientAPQTest {

    private val objectMapper = jacksonObjectMapper()
    private val json = Json

    @BeforeEach
    fun setUp() {
        WireMock.reset()
    }

    // ---------------------------------------------------------------
    // APQ GET – request with non-null extensions (covers let branch)
    // ---------------------------------------------------------------

    @Test
    fun `should merge custom extensions with APQ extension on GET persisted query hit`() {
        // Arrange
        val expectedResponse = JacksonGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .get(WireMock.urlPathEqualTo("/graphql"))
                .withHeader("Content-Type", EqualToPattern("application/x-www-form-urlencoded"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(enabled = true)
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQueryWithExtensions())
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
            assertNull(result.errors)
        }
    }

    @Test
    fun `should merge custom extensions with APQ extension on GET and fallback with full query`() {
        // Arrange - first request (extension only) returns error
        val errorResponse = JacksonGraphQLResponse(
            data = null,
            errors = listOf(JacksonGraphQLError(message = "PersistedQueryNotFound")),
            extensions = mapOf("classification" to "PersistedQueryNotFound")
        )
        WireMock.stubFor(
            WireMock
                .get("""/graphql?extension=%7B%22persistedQuery%22%3A%7B%22version%22%3A1%2C%22sha256Hash%22%3A%22dd79d72356e3cfd09a542b572c3c73e4e8d90c1c7d5c27d74bcff4e7423178ae%22%7D%7D""")
                .withHeader("Content-Type", EqualToPattern("application/x-www-form-urlencoded"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(errorResponse))
                )
        )

        // Second request (with query + extension) returns success
        val expectedResponse = JacksonGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .get(WireMock.urlPathEqualTo("/graphql"))
                .withQueryParam("query", WireMock.matching(".*"))
                .withQueryParam("extension", WireMock.matching(".*"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(enabled = true)
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQueryWithExtensions())
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
        }
    }

    // ---------------------------------------------------------------
    // APQ POST – request with non-null extensions (covers let branch)
    // ---------------------------------------------------------------

    @Test
    fun `should merge custom extensions with APQ extension on POST persisted query hit`() {
        // Arrange
        val expectedResponse = JacksonGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .withHeader("Content-Type", EqualToPattern("application/json"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(
                enabled = true,
                httpMethod = AutomaticPersistedQueriesSettings.HttpMethod.POST
            )
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQueryWithExtensions())
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
            assertNull(result.errors)
        }
    }

    @Test
    fun `should merge custom extensions with APQ extension on POST and fallback with full query`() {
        // Arrange - first request returns error, second returns success
        val errorResponse = JacksonGraphQLResponse(
            data = null,
            errors = listOf(JacksonGraphQLError(message = "PersistedQueryNotFound")),
            extensions = mapOf("classification" to "PersistedQueryNotFound")
        )

        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .inScenario("APQ POST extensions fallback")
                .whenScenarioStateIs("Started")
                .withHeader("Content-Type", EqualToPattern("application/json"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(errorResponse))
                )
                .willSetStateTo("first-called")
        )

        val expectedResponse = JacksonGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .inScenario("APQ POST extensions fallback")
                .whenScenarioStateIs("first-called")
                .withHeader("Content-Type", EqualToPattern("application/json"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(
                enabled = true,
                httpMethod = AutomaticPersistedQueriesSettings.HttpMethod.POST
            )
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQueryWithExtensions())
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
        }
    }

    // ---------------------------------------------------------------
    // APQ – null data with empty errors triggers fallback
    // ---------------------------------------------------------------

    @Test
    fun `should fallback to full query on GET when first response has null data and no errors`() {
        // Arrange - first response: null data, no errors -> should fall through
        val nullDataResponse = JacksonGraphQLResponse<HelloWorldResult>(data = null)
        WireMock.stubFor(
            WireMock
                .get("""/graphql?extension=%7B%22persistedQuery%22%3A%7B%22version%22%3A1%2C%22sha256Hash%22%3A%22dd79d72356e3cfd09a542b572c3c73e4e8d90c1c7d5c27d74bcff4e7423178ae%22%7D%7D""")
                .withHeader("Content-Type", EqualToPattern("application/x-www-form-urlencoded"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(nullDataResponse))
                )
        )

        // Second response with query + extension: success
        val expectedResponse = JacksonGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .get(
                    """
                        |/graphql?query=%7B%22query%22%3A%22query+HelloWorldQuery+%7B+helloWorld+%7D%22%2C%22operationName%22%3A%22HelloWorld%22%7D&
                        |extension=%7B%22persistedQuery%22%3A%7B%22version%22%3A1%2C%22sha256Hash%22%3A%22dd79d72356e3cfd09a542b572c3c73e4e8d90c1c7d5c27d74bcff4e7423178ae%22%7D%7D
                    """.trimMargin().replace("\n", "")
                )
                .withHeader("Content-Type", EqualToPattern("application/x-www-form-urlencoded"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(enabled = true)
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQuery())
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
        }
    }

    @Test
    fun `should fallback to full query on POST when first response has null data and no errors`() {
        // Arrange - first response: null data, no errors -> should fall through
        val nullDataResponse = JacksonGraphQLResponse<HelloWorldResult>(data = null)

        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .inScenario("APQ POST null data fallback")
                .whenScenarioStateIs("Started")
                .withHeader("Content-Type", EqualToPattern("application/json"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(nullDataResponse))
                )
                .willSetStateTo("first-called")
        )

        val expectedResponse = JacksonGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .inScenario("APQ POST null data fallback")
                .whenScenarioStateIs("first-called")
                .withHeader("Content-Type", EqualToPattern("application/json"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(
                enabled = true,
                httpMethod = AutomaticPersistedQueriesSettings.HttpMethod.POST
            )
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQuery())
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
        }
    }

    // ---------------------------------------------------------------
    // APQ with Kotlinx serialization
    // ---------------------------------------------------------------

    @Test
    fun `should execute APQ GET request with kotlinx serialization`() {
        // Arrange
        val expectedResponse = KotlinxGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .get(WireMock.urlPathEqualTo("/graphql"))
                .withHeader("Content-Type", EqualToPattern("application/x-www-form-urlencoded"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(json.encodeToString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientKotlinxSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(enabled = true)
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQuery())
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
            assertNull(result.errors)
        }
    }

    @Test
    fun `should fallback on APQ GET with kotlinx when first response has errors`() {
        // Arrange - first request (extension only) returns error
        val errorResponse = KotlinxGraphQLResponse(
            data = null,
            errors = listOf(KotlinxGraphQLError(message = "PersistedQueryNotFound"))
        )
        WireMock.stubFor(
            WireMock
                .get("""/graphql?extension=%7B%22persistedQuery%22%3A%7B%22version%22%3A1%2C%22sha256Hash%22%3A%22dd79d72356e3cfd09a542b572c3c73e4e8d90c1c7d5c27d74bcff4e7423178ae%22%7D%7D""")
                .withHeader("Content-Type", EqualToPattern("application/x-www-form-urlencoded"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(json.encodeToString(errorResponse))
                )
        )

        // Second request with full query
        val expectedResponse = KotlinxGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .get(WireMock.urlPathEqualTo("/graphql"))
                .withQueryParam("query", WireMock.matching(".*"))
                .withQueryParam("extension", WireMock.matching(".*"))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(json.encodeToString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientKotlinxSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(enabled = true)
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQuery())
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
        }
    }

    // ---------------------------------------------------------------
    // Batch request with custom headers
    // ---------------------------------------------------------------

    @Test
    fun `should execute batch request with custom request customizer`() {
        // Arrange
        val expectedResponse = listOf(
            JacksonGraphQLResponse(data = HelloWorldResult("Hello World!")),
            JacksonGraphQLResponse(data = GoodbyeWorldResult("Goodbye World!"))
        )
        val customHeaderName = "X-Batch-Header"
        val customHeaderValue = "BatchValue"
        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .withHeader(customHeaderName, EqualToPattern(customHeaderValue))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer()
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(listOf(HelloWorldQuery(), GoodbyeWorldQuery())) {
                header(customHeaderName, customHeaderValue)
            }
            assertEquals(2, result.size)
            assertNotNull(result[0].data)
            assertNotNull(result[1].data)
        }
    }

    // ---------------------------------------------------------------
    // Non-OK HTTP on APQ GET
    // ---------------------------------------------------------------

    @Test
    fun `should handle non-OK HTTP response on APQ GET`() {
        // Arrange
        WireMock.stubFor(
            WireMock
                .get(WireMock.urlPathEqualTo("/graphql"))
                .willReturn(WireMock.aResponse().withStatus(500).withBody("Internal Server Error"))
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(enabled = true)
        )

        // Act & Assert
        runBlocking {
            val exception = assertFailsWith<WebClientResponseException> {
                client.execute(HelloWorldQuery())
            }
            assertEquals(500, exception.statusCode.value())
        }
    }

    // ---------------------------------------------------------------
    // APQ POST with custom request customizer
    // ---------------------------------------------------------------

    @Test
    fun `should apply request customizer on APQ POST persisted query hit`() {
        // Arrange
        val expectedResponse = JacksonGraphQLResponse(data = HelloWorldResult("Hello World!"))
        val customHeaderName = "X-APQ-Header"
        val customHeaderValue = "APQValue"
        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .withHeader("Content-Type", EqualToPattern("application/json"))
                .withHeader(customHeaderName, EqualToPattern(customHeaderValue))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(
                enabled = true,
                httpMethod = AutomaticPersistedQueriesSettings.HttpMethod.POST
            )
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQuery()) {
                header(customHeaderName, customHeaderValue)
            }
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
        }
    }

    @Test
    fun `should apply request customizer on APQ POST with fallback`() {
        // Arrange - use WireMock scenarios for sequential responses
        val errorResponse = JacksonGraphQLResponse(
            data = null,
            errors = listOf(JacksonGraphQLError(message = "PersistedQueryNotFound"))
        )
        val customHeaderName = "X-APQ-Fallback"
        val customHeaderValue = "FallbackValue"

        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .inScenario("APQ POST customizer fallback")
                .whenScenarioStateIs("Started")
                .withHeader("Content-Type", EqualToPattern("application/json"))
                .withHeader(customHeaderName, EqualToPattern(customHeaderValue))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(errorResponse))
                )
                .willSetStateTo("first-called")
        )

        val expectedResponse = JacksonGraphQLResponse(data = HelloWorldResult("Hello World!"))
        WireMock.stubFor(
            WireMock
                .post("/graphql")
                .inScenario("APQ POST customizer fallback")
                .whenScenarioStateIs("first-called")
                .withHeader("Content-Type", EqualToPattern("application/json"))
                .withHeader(customHeaderName, EqualToPattern(customHeaderValue))
                .willReturn(
                    WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(objectMapper.writeValueAsString(expectedResponse))
                )
        )

        val client = GraphQLWebClient(
            url = "${wireMockServer.baseUrl()}/graphql",
            serializer = GraphQLClientJacksonSerializer(),
            automaticPersistedQueriesSettings = AutomaticPersistedQueriesSettings(
                enabled = true,
                httpMethod = AutomaticPersistedQueriesSettings.HttpMethod.POST
            )
        )

        // Act & Assert
        runBlocking {
            val result = client.execute(HelloWorldQuery()) {
                header(customHeaderName, customHeaderValue)
            }
            assertNotNull(result)
            assertNotNull(result.data)
            assertEquals("Hello World!", result.data?.helloWorld)
        }
    }

    // ---------------------------------------------------------------
    // Test fixtures
    // ---------------------------------------------------------------

    @Serializable
    data class HelloWorldResult(val helloWorld: String)

    @Serializable
    data class GoodbyeWorldResult(val goodbyeWorld: String)

    @Serializable
    class HelloWorldQuery : GraphQLClientRequest<HelloWorldResult> {
        override val query: String = "query HelloWorldQuery { helloWorld }"
        override val operationName: String = "HelloWorld"
        override fun responseType(): KClass<HelloWorldResult> = HelloWorldResult::class
    }

    class HelloWorldQueryWithExtensions : GraphQLClientRequest<HelloWorldResult> {
        override val query: String = "query HelloWorldQuery { helloWorld }"
        override val operationName: String = "HelloWorld"
        override val extensions: Map<String, Any> = mapOf("customKey" to "customValue")
        override fun responseType(): KClass<HelloWorldResult> = HelloWorldResult::class
    }

    @Serializable
    class GoodbyeWorldQuery : GraphQLClientRequest<GoodbyeWorldResult> {
        override val query: String = "query GoodbyeWorldQuery { goodbyeWorld }"
        override val operationName: String = "GoodbyeWorld"
        override fun responseType(): KClass<GoodbyeWorldResult> = GoodbyeWorldResult::class
    }

    companion object {
        internal val wireMockServer: WireMockServer = WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort())

        @BeforeAll
        @JvmStatic
        fun oneTimeSetup() {
            wireMockServer.start()
            WireMock.configureFor(wireMockServer.port())
        }

        @AfterAll
        @JvmStatic
        fun oneTimeTearDown() {
            wireMockServer.stop()
        }
    }
}
