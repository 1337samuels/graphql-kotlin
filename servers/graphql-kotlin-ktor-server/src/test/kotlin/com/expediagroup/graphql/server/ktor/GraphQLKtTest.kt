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

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GraphQLKtTest {

    @Test
    fun `toTopLevelObjects should convert list of objects to TopLevelObjects`() {
        // Arrange
        val obj1 = "hello"
        val obj2 = 42
        val list = listOf(obj1, obj2)

        // Act
        val result = list.toTopLevelObjects()

        // Assert
        assertEquals(2, result.size)
        assertEquals(obj1, result[0].obj)
        assertEquals(obj2, result[1].obj)
    }

    @Test
    fun `toTopLevelObjects should return empty list for empty input`() {
        // Arrange
        val list = emptyList<Any>()

        // Act
        val result = list.toTopLevelObjects()

        // Assert
        assertTrue(result.isEmpty())
    }

    @Test
    fun `toTopLevelObjects should handle single element list`() {
        // Arrange
        val obj = object {}
        val list = listOf(obj)

        // Act
        val result = list.toTopLevelObjects()

        // Assert
        assertEquals(1, result.size)
        assertEquals(obj, result[0].obj)
    }

    @Test
    fun `toTopLevelObjects should preserve object types`() {
        // Arrange
        data class TestObj(val value: Int)
        val obj = TestObj(42)
        val list = listOf(obj)

        // Act
        val result = list.toTopLevelObjects()

        // Assert
        assertEquals(1, result.size)
        assertEquals(obj, result[0].obj)
        assertEquals(TestObj::class, result[0].kClass)
    }
}
