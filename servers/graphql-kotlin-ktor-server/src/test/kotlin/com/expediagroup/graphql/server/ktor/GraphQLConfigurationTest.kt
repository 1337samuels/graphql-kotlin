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

import com.expediagroup.graphql.apq.cache.DefaultAutomaticPersistedQueriesCache
import com.expediagroup.graphql.generator.execution.SimpleKotlinDataFetcherFactoryProvider
import com.expediagroup.graphql.generator.hooks.FlowSubscriptionSchemaGeneratorHooks
import com.expediagroup.graphql.generator.scalars.IDValueUnboxer
import com.expediagroup.graphql.server.ktor.subscriptions.DefaultKtorGraphQLSubscriptionContextFactory
import com.expediagroup.graphql.server.ktor.subscriptions.DefaultKtorGraphQLSubscriptionHooks
import com.expediagroup.graphql.server.ktor.subscriptions.DefaultKtorGraphQLSubscriptionRequestParser
import graphql.execution.SimpleDataFetcherExceptionHandler
import io.ktor.server.config.MapApplicationConfig
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GraphQLConfigurationTest {

    @Test
    fun `GraphQLConfiguration should initialize with default values`() {
        // Arrange
        val config = MapApplicationConfig()

        // Act
        val graphQLConfig = GraphQLConfiguration(config)

        // Assert
        assertNotNull(graphQLConfig.schema)
        assertNotNull(graphQLConfig.engine)
        assertNotNull(graphQLConfig.server)
    }

    @Test
    fun `schema configuration should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val graphQLConfig = GraphQLConfiguration(config)

        // Act
        graphQLConfig.schema {
            packages = listOf("com.example")
        }

        // Assert
        assertEquals(listOf("com.example"), graphQLConfig.schema.packages)
    }

    @Test
    fun `engine configuration should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val graphQLConfig = GraphQLConfiguration(config)

        // Act
        graphQLConfig.engine {
            instrumentations = emptyList()
        }

        // Assert
        assertTrue(graphQLConfig.engine.instrumentations.isEmpty())
    }

    @Test
    fun `server configuration should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val graphQLConfig = GraphQLConfiguration(config)

        // Act
        graphQLConfig.server {
            jacksonConfiguration = {}
        }

        // Assert
        assertNotNull(graphQLConfig.server.jacksonConfiguration)
    }

    @Test
    fun `SchemaConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val schemaConfig = GraphQLConfiguration.SchemaConfiguration(config)

        // Assert
        assertNull(schemaConfig.packages)
        assertTrue(schemaConfig.queries.isEmpty())
        assertTrue(schemaConfig.mutations.isEmpty())
        assertTrue(schemaConfig.subscriptions.isEmpty())
        assertNull(schemaConfig.schemaObject)
        assertNotNull(schemaConfig.topLevelNames)
        assertIs<FlowSubscriptionSchemaGeneratorHooks>(schemaConfig.hooks)
        assertNotNull(schemaConfig.federation)
        assertNull(schemaConfig.typeHierarchy)
    }

    @Test
    fun `SchemaConfiguration should read packages from ApplicationConfig`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.schema.packages", listOf("com.example.graphql", "com.example.models"))

        // Act
        val schemaConfig = GraphQLConfiguration.SchemaConfiguration(config)

        // Assert
        assertEquals(listOf("com.example.graphql", "com.example.models"), schemaConfig.packages)
    }

    @Test
    fun `SchemaConfiguration federation should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val schemaConfig = GraphQLConfiguration.SchemaConfiguration(config)

        // Act
        schemaConfig.federation {
            enabled = true
        }

        // Assert
        assertTrue(schemaConfig.federation.enabled)
    }

    @Test
    fun `FederationConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val federationConfig = GraphQLConfiguration.FederationConfiguration(config)

        // Assert
        assertFalse(federationConfig.enabled)
        assertNull(federationConfig.entities)
        assertNotNull(federationConfig.tracing)
    }

    @Test
    fun `FederationConfiguration should read enabled from ApplicationConfig`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.schema.federation.enabled", "true")

        // Act
        val federationConfig = GraphQLConfiguration.FederationConfiguration(config)

        // Assert
        assertTrue(federationConfig.enabled)
    }

    @Test
    fun `FederationConfiguration tracing should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val federationConfig = GraphQLConfiguration.FederationConfiguration(config)

        // Act
        federationConfig.tracing {
            enabled = false
            debug = true
        }

        // Assert
        assertFalse(federationConfig.tracing.enabled)
        assertTrue(federationConfig.tracing.debug)
    }

    @Test
    fun `FederationTracingConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val tracingConfig = GraphQLConfiguration.FederationTracingConfiguration(config)

        // Assert
        assertTrue(tracingConfig.enabled)
        assertFalse(tracingConfig.debug)
    }

    @Test
    fun `FederationTracingConfiguration should read from ApplicationConfig`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.schema.federation.tracing.enabled", "false")

        // Act
        val tracingConfig = GraphQLConfiguration.FederationTracingConfiguration(config)

        // Assert
        assertFalse(tracingConfig.enabled)
    }

    @Test
    fun `EngineConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val engineConfig = GraphQLConfiguration.EngineConfiguration(config)

        // Assert
        assertFalse(engineConfig.automaticPersistedQueries.enabled)
        assertFalse(engineConfig.batching.enabled)
        assertTrue(engineConfig.introspection.enabled)
        assertIs<SimpleKotlinDataFetcherFactoryProvider>(engineConfig.dataFetcherFactoryProvider)
        assertNotNull(engineConfig.dataLoaderRegistryFactory)
        assertIs<SimpleDataFetcherExceptionHandler>(engineConfig.exceptionHandler)
        assertNull(engineConfig.executionIdProvider)
        assertIs<IDValueUnboxer>(engineConfig.idValueUnboxer)
        assertTrue(engineConfig.instrumentations.isEmpty())
        assertNull(engineConfig.preparsedDocumentProvider)
    }

    @Test
    fun `EngineConfiguration automaticPersistedQueries should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val engineConfig = GraphQLConfiguration.EngineConfiguration(config)

        // Act
        engineConfig.automaticPersistedQueries {
            enabled = true
        }

        // Assert
        assertTrue(engineConfig.automaticPersistedQueries.enabled)
    }

    @Test
    fun `EngineConfiguration batching should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val engineConfig = GraphQLConfiguration.EngineConfiguration(config)

        // Act
        engineConfig.batching {
            enabled = true
            strategy = GraphQLConfiguration.BatchingStrategy.SYNC_EXHAUSTION
        }

        // Assert
        assertTrue(engineConfig.batching.enabled)
        assertEquals(GraphQLConfiguration.BatchingStrategy.SYNC_EXHAUSTION, engineConfig.batching.strategy)
    }

    @Test
    fun `EngineConfiguration introspection should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val engineConfig = GraphQLConfiguration.EngineConfiguration(config)

        // Act
        engineConfig.introspection {
            enabled = false
        }

        // Assert
        assertFalse(engineConfig.introspection.enabled)
    }

    @Test
    fun `IntrospectionConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val introspectionConfig = GraphQLConfiguration.IntrospectionConfiguration(config)

        // Assert
        assertTrue(introspectionConfig.enabled)
    }

    @Test
    fun `IntrospectionConfiguration should read from ApplicationConfig`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.engine.introspection.enabled", "false")

        // Act
        val introspectionConfig = GraphQLConfiguration.IntrospectionConfiguration(config)

        // Assert
        assertFalse(introspectionConfig.enabled)
    }

    @Test
    fun `BatchingConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val batchingConfig = GraphQLConfiguration.BatchingConfiguration(config)

        // Assert
        assertFalse(batchingConfig.enabled)
        assertEquals(GraphQLConfiguration.BatchingStrategy.SYNC_EXHAUSTION, batchingConfig.strategy)
    }

    @Test
    fun `BatchingConfiguration should read enabled from ApplicationConfig`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.engine.batching.enabled", "true")

        // Act
        val batchingConfig = GraphQLConfiguration.BatchingConfiguration(config)

        // Assert
        assertTrue(batchingConfig.enabled)
    }

    @Test
    fun `BatchingConfiguration should read strategy from ApplicationConfig`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.engine.batching.strategy", "SYNC_EXHAUSTION")

        // Act
        val batchingConfig = GraphQLConfiguration.BatchingConfiguration(config)

        // Assert
        assertEquals(GraphQLConfiguration.BatchingStrategy.SYNC_EXHAUSTION, batchingConfig.strategy)
    }

    @Test
    fun `BatchingConfiguration should default strategy for unknown value`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.engine.batching.strategy", "UNKNOWN_STRATEGY")

        // Act
        val batchingConfig = GraphQLConfiguration.BatchingConfiguration(config)

        // Assert
        assertEquals(GraphQLConfiguration.BatchingStrategy.SYNC_EXHAUSTION, batchingConfig.strategy)
    }

    @Test
    fun `AutomaticPersistedQueriesConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val apqConfig = GraphQLConfiguration.AutomaticPersistedQueriesConfiguration(config)

        // Assert
        assertFalse(apqConfig.enabled)
        assertIs<DefaultAutomaticPersistedQueriesCache>(apqConfig.cache)
    }

    @Test
    fun `AutomaticPersistedQueriesConfiguration should read enabled from ApplicationConfig`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.engine.automaticPersistedQueries.enabled", "true")

        // Act
        val apqConfig = GraphQLConfiguration.AutomaticPersistedQueriesConfiguration(config)

        // Assert
        assertTrue(apqConfig.enabled)
    }

    @Test
    fun `ServerConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val serverConfig = GraphQLConfiguration.ServerConfiguration(config)

        // Assert
        assertIs<DefaultKtorGraphQLContextFactory>(serverConfig.contextFactory)
        assertNotNull(serverConfig.jacksonConfiguration)
        assertIs<KtorGraphQLRequestParser>(serverConfig.requestParser)
        assertNotNull(serverConfig.subscriptions)
    }

    @Test
    fun `ServerConfiguration subscriptions should apply lambda`() {
        // Arrange
        val config = MapApplicationConfig()
        val serverConfig = GraphQLConfiguration.ServerConfiguration(config)

        // Act
        serverConfig.subscriptions {
            connectionInitTimeout = 30_000
        }

        // Assert
        assertEquals(30_000, serverConfig.subscriptions.connectionInitTimeout)
    }

    @Test
    fun `KtorSubscriptionConfiguration should have correct defaults`() {
        // Arrange & Act
        val config = MapApplicationConfig()
        val subscriptionConfig = GraphQLConfiguration.KtorSubscriptionConfiguration(config)

        // Assert
        assertIs<DefaultKtorGraphQLSubscriptionRequestParser>(subscriptionConfig.requestParser)
        assertIs<DefaultKtorGraphQLSubscriptionContextFactory>(subscriptionConfig.contextFactory)
        assertIs<DefaultKtorGraphQLSubscriptionHooks>(subscriptionConfig.hooks)
        assertEquals(60_000, subscriptionConfig.connectionInitTimeout)
    }

    @Test
    fun `KtorSubscriptionConfiguration should read connectionInitTimeout from ApplicationConfig`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.server.subscription.connectionInitTimeout", "5000")

        // Act
        val subscriptionConfig = GraphQLConfiguration.KtorSubscriptionConfiguration(config)

        // Assert
        assertEquals(5000, subscriptionConfig.connectionInitTimeout)
    }

    @Test
    fun `KtorSubscriptionConfiguration should use default timeout for invalid value`() {
        // Arrange
        val config = MapApplicationConfig()
        config.put("graphql.server.subscription.connectionInitTimeout", "not-a-number")

        // Act
        val subscriptionConfig = GraphQLConfiguration.KtorSubscriptionConfiguration(config)

        // Assert
        assertEquals(60_000, subscriptionConfig.connectionInitTimeout)
    }

    @Test
    fun `BatchingStrategy enum should contain SYNC_EXHAUSTION`() {
        // Arrange & Act
        val values = GraphQLConfiguration.BatchingStrategy.values()

        // Assert
        assertEquals(1, values.size)
        assertEquals(GraphQLConfiguration.BatchingStrategy.SYNC_EXHAUSTION, values[0])
    }
}
