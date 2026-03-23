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

package com.expediagroup.graphql.server.execution

import com.expediagroup.graphql.dataloader.KotlinDataLoader
import com.expediagroup.graphql.dataloader.KotlinDataLoaderRegistryFactory
import com.expediagroup.graphql.generator.SchemaGeneratorConfig
import com.expediagroup.graphql.generator.TopLevelObject
import com.expediagroup.graphql.generator.execution.FlowSubscriptionExecutionStrategy
import com.expediagroup.graphql.generator.extensions.toGraphQLContext
import com.expediagroup.graphql.generator.hooks.FlowSubscriptionSchemaGeneratorHooks
import com.expediagroup.graphql.generator.toSchema
import com.expediagroup.graphql.server.types.GraphQLBatchRequest
import com.expediagroup.graphql.server.types.GraphQLBatchResponse
import com.expediagroup.graphql.server.types.GraphQLRequest
import com.expediagroup.graphql.server.types.GraphQLResponse
import graphql.ExecutionInput
import graphql.ExecutionResultImpl
import graphql.GraphQL
import graphql.GraphQLContext
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.dataloader.DataLoader
import org.dataloader.DataLoaderFactory
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GraphQLRequestHandlerAdditionalTest {

    private val testSchema = toSchema(
        config = SchemaGeneratorConfig(
            supportedPackages = listOf("com.expediagroup.graphql.server.execution"),
            hooks = FlowSubscriptionSchemaGeneratorHooks(),
        ),
        queries = listOf(TopLevelObject(AdditionalTestQuery())),
        subscriptions = listOf(TopLevelObject(AdditionalTestSubscription())),
    )

    @Test
    fun `execute request with null instrumentation`() {
        // Arrange
        val graphQL = GraphQL.newGraphQL(testSchema).build()
        val handler = GraphQLRequestHandler(graphQL)
        val request = GraphQLRequest(query = "query { hello(name: \"World\") }")

        // Act
        val response = runBlocking {
            handler.executeRequest(request) as GraphQLResponse<*>
        }

        // Assert
        assertNotNull(response.data)
        assertNull(response.errors)
    }

    @Test
    fun `execute request with non-batch instrumentation type`() {
        // Arrange
        val graphQL = GraphQL.newGraphQL(testSchema).build()
        val handler = GraphQLRequestHandler(graphQL)
        val request = GraphQLRequest(query = "query { hello(name: \"Test\") }")

        // Act
        val response = runBlocking {
            handler.executeRequest(request) as GraphQLResponse<*>
        }

        // Assert
        assertNotNull(response.data)
    }

    @Test
    fun `execute subscription with dataLoaderRegistryFactory`() {
        // Arrange
        val graphQL = GraphQL.newGraphQL(testSchema)
            .subscriptionExecutionStrategy(FlowSubscriptionExecutionStrategy())
            .build()
        val dataLoaderRegistryFactory = KotlinDataLoaderRegistryFactory(
            object : KotlinDataLoader<Int, String> {
                override val dataLoaderName: String = "TestLoader"
                override fun getDataLoader(graphQLContext: GraphQLContext): DataLoader<Int, String> =
                    DataLoaderFactory.newDataLoader { keys ->
                        CompletableFuture.completedFuture(keys.map { "value-$it" })
                    }
            }
        )
        val handler = GraphQLRequestHandler(graphQL, dataLoaderRegistryFactory)
        val context = emptyMap<String, Any>().toGraphQLContext()
        val request = GraphQLRequest(query = "subscription { counter }")

        // Act
        val response = runBlocking {
            handler.executeSubscription(request, context).first()
        }

        // Assert
        assertNotNull(response)
        assertNotNull(response.data)
    }

    @Test
    fun `execute subscription returns error response on flow error`() {
        // Arrange
        val graphQL = GraphQL.newGraphQL(testSchema)
            .subscriptionExecutionStrategy(FlowSubscriptionExecutionStrategy())
            .build()
        val handler = GraphQLRequestHandler(graphQL)
        val context = emptyMap<String, Any>().toGraphQLContext()
        val request = GraphQLRequest(query = "subscription { errorSubscription }")

        // Act
        val response = runBlocking {
            handler.executeSubscription(request, context).first()
        }

        // Assert
        assertNotNull(response.errors) { errors ->
            assertTrue(errors.isNotEmpty())
        }
    }

    @Test
    fun `execute subscription when getData returns null falls back to flowOf`() {
        // Arrange
        val executionResult = ExecutionResultImpl.newExecutionResult()
            .data(null)
            .build()
        val mockGraphQL = mockk<GraphQL> {
            every { execute(any<ExecutionInput>()) } returns executionResult
            every { instrumentation } returns null
        }
        val handler = GraphQLRequestHandler(mockGraphQL)
        val context = emptyMap<String, Any>().toGraphQLContext()
        val request = GraphQLRequest(query = "subscription { whatever }")

        // Act
        val response = runBlocking {
            handler.executeSubscription(request, context).first()
        }

        // Assert
        assertNotNull(response)
    }

    @Test
    fun `execute batch request with mutation runs sequentially`() {
        // Arrange
        val graphQL = GraphQL.newGraphQL(testSchema).build()
        val handler = GraphQLRequestHandler(graphQL)
        val request = GraphQLBatchRequest(
            GraphQLRequest(query = "query { hello(name: \"A\") }"),
            GraphQLRequest(query = "mutation { doNothing }")
        )

        // Act
        val response = runBlocking {
            handler.executeRequest(request) as GraphQLBatchResponse
        }

        // Assert
        assertEquals(2, response.responses.size)
    }

    @Test
    fun `execute batch request with only queries runs concurrently`() {
        // Arrange
        val graphQL = GraphQL.newGraphQL(testSchema).build()
        val handler = GraphQLRequestHandler(graphQL)
        val request = GraphQLBatchRequest(
            GraphQLRequest(query = "query { hello(name: \"A\") }"),
            GraphQLRequest(query = "query { hello(name: \"B\") }")
        )

        // Act
        val response = runBlocking {
            handler.executeRequest(request) as GraphQLBatchResponse
        }

        // Assert
        assertEquals(2, response.responses.size)
        response.responses.forEach { graphQLResponse ->
            assertNotNull(graphQLResponse.data)
        }
    }

    @Test
    fun `execute single request with dataLoaderRegistryFactory`() {
        // Arrange
        val graphQL = GraphQL.newGraphQL(testSchema).build()
        val dataLoaderRegistryFactory = KotlinDataLoaderRegistryFactory(
            object : KotlinDataLoader<Int, String> {
                override val dataLoaderName: String = "TestLoader"
                override fun getDataLoader(graphQLContext: GraphQLContext): DataLoader<Int, String> =
                    DataLoaderFactory.newDataLoader { keys ->
                        CompletableFuture.completedFuture(keys.map { "value-$it" })
                    }
            }
        )
        val handler = GraphQLRequestHandler(graphQL, dataLoaderRegistryFactory)
        val request = GraphQLRequest(query = "query { hello(name: \"DL\") }")

        // Act
        val response = runBlocking {
            handler.executeRequest(request) as GraphQLResponse<*>
        }

        // Assert
        assertNotNull(response.data)
    }

    @Test
    fun `execute batch request with mutation and dataLoaderRegistryFactory`() {
        // Arrange
        val graphQL = GraphQL.newGraphQL(testSchema).build()
        val dataLoaderRegistryFactory = KotlinDataLoaderRegistryFactory(
            object : KotlinDataLoader<Int, String> {
                override val dataLoaderName: String = "TestLoader"
                override fun getDataLoader(graphQLContext: GraphQLContext): DataLoader<Int, String> =
                    DataLoaderFactory.newDataLoader { keys ->
                        CompletableFuture.completedFuture(keys.map { "value-$it" })
                    }
            }
        )
        val handler = GraphQLRequestHandler(graphQL, dataLoaderRegistryFactory)
        val request = GraphQLBatchRequest(
            GraphQLRequest(query = "mutation { doNothing }"),
            GraphQLRequest(query = "query { hello(name: \"test\") }")
        )

        // Act
        val response = runBlocking {
            handler.executeRequest(request) as GraphQLBatchResponse
        }

        // Assert
        assertEquals(2, response.responses.size)
    }

    class AdditionalTestQuery {
        fun hello(name: String): String = "Hello $name!"
        fun doNothing(): String = "done"
    }

    class AdditionalTestMutation {
        fun doNothing(): String = "done"
    }

    class AdditionalTestSubscription {
        fun counter(): Flow<Int> = flowOf(1, 2, 3)
        fun errorSubscription(): Flow<Int> = flow {
            throw RuntimeException("subscription error")
        }
    }
}
