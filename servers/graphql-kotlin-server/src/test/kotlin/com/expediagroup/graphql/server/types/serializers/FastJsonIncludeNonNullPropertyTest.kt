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

package com.expediagroup.graphql.server.types.serializers

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FastJsonIncludeNonNullPropertyTest {

    private val filter = FastJsonIncludeNonNullProperty()

    @Test
    fun `apply returns true for non-null value`() {
        // Arrange
        val value = "test"

        // Act
        val result = filter.apply(Any(), "field", value)

        // Assert
        assertTrue(result)
    }

    @Test
    fun `apply returns false for null value`() {
        // Arrange
        val value: Any? = null

        // Act
        val result = filter.apply(Any(), "field", value)

        // Assert
        assertFalse(result)
    }

    @Test
    fun `apply returns true for empty string`() {
        // Arrange
        val value = ""

        // Act
        val result = filter.apply(Any(), "field", value)

        // Assert
        assertTrue(result)
    }

    @Test
    fun `apply returns true for zero integer`() {
        // Arrange
        val value = 0

        // Act
        val result = filter.apply(Any(), "field", value)

        // Assert
        assertTrue(result)
    }

    @Test
    fun `apply returns true for empty list`() {
        // Arrange
        val value = emptyList<Any>()

        // Act
        val result = filter.apply(Any(), "field", value)

        // Assert
        assertTrue(result)
    }

    @Test
    fun `apply with null object and null name`() {
        // Arrange & Act
        val result = filter.apply(null, null, "value")

        // Assert
        assertTrue(result)
    }

    @Test
    fun `apply with null object and null name and null value`() {
        // Arrange & Act
        val result = filter.apply(null, null, null)

        // Assert
        assertFalse(result)
    }
}
