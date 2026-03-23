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

package com.expediagroup.graphql.server.exception

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class MissingDataLoaderExceptionTest {

    @Test
    fun `exception message includes data loader name`() {
        // Arrange
        val dataLoaderName = "UserDataLoader"

        // Act
        val exception = MissingDataLoaderException(dataLoaderName)

        // Assert
        assertEquals("No data loader called UserDataLoader was found", exception.message)
    }

    @Test
    fun `exception is an IllegalArgumentException`() {
        // Arrange & Act
        val exception = MissingDataLoaderException("TestLoader")

        // Assert
        assertIs<IllegalArgumentException>(exception)
    }

    @Test
    fun `exception with empty name`() {
        // Arrange & Act
        val exception = MissingDataLoaderException("")

        // Assert
        assertEquals("No data loader called  was found", exception.message)
    }
}
