package com.kaptrescue.stubs

import com.kaptrescue.core.model.Evidence
import com.kaptrescue.core.model.EvidenceType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class StubAnalyzerTest {

    private val analyzer = StubAnalyzer()

    @Test
    fun testAnalyzeEmptyStubs(@TempDir tempDir: Path) {
        val stubDir = tempDir.resolve("stubs")
        Files.createDirectories(stubDir)

        val result = analyzer.analyzeStubs(listOf(stubDir), "app", "debug")

        assert(result.isEmpty == true) { "Should detect empty stubs" }
        assert(result.totalFiles == 0) { "Should have zero files" }
        assert(result.hasExpectedStructure == false) { "Should not have expected structure" }
        val emptyEvidence = result.evidence.find { it.description.contains("empty") }
        assert(emptyEvidence != null) { "Should have evidence about empty stubs" }
    }

    @Test
    fun testAnalyzeStubsWithFiles(@TempDir tempDir: Path) {
        val stubDir = tempDir.resolve("stubs/com/example")
        Files.createDirectories(stubDir)

        val entityFile = stubDir.resolve("User.java")
        Files.writeString(entityFile, """
            package com.example;

            import androidx.room.Entity;
            import androidx.room.PrimaryKey;

            @Entity
            public class User {
                @PrimaryKey
                public long id;
                public String name;
            }
        """.trimIndent())

        val daoFile = stubDir.resolve("UserDao.java")
        Files.writeString(daoFile, """
            package com.example;

            import androidx.room.Dao;
            import androidx.room.Query;

            @Dao
            public interface UserDao {
                @Query("SELECT * FROM user")
                public java.util.List<User> getAll();
            }
        """.trimIndent())

        val result = analyzer.analyzeStubs(listOf(stubDir.getParent().getParent()), "app", "debug")

        assert(result.isEmpty == false) { "Should not be empty" }
        assert(result.totalFiles >= 2) { "Should have at least 2 files" }
        assert(result.hasExpectedStructure == true) { "Should have expected structure (Entity, Dao)" }
        assert(result.files.size >= 2) { "Should have file info for each" }

        val entityInfo = result.files.find { it.className == "User" && it.annotations.contains("Entity") }
        assert(entityInfo != null) { "Should detect Entity annotation" }
    }

    @Test
    fun testAnalyzeStubsWithEmptyFiles(@TempDir tempDir: Path) {
        val stubDir = tempDir.resolve("stubs/com/example")
        Files.createDirectories(stubDir)

        val emptyFile = stubDir.resolve("Empty.java")
        Files.writeString(emptyFile, "")

        val result = analyzer.analyzeStubs(listOf(stubDir.getParent().getParent()), "app", "debug")

        assert(result.isEmpty == false) { "Directory exists but file is empty" }
        assert(result.totalFiles == 1) { "Should count the file" }
        val emptyFileInfo = result.files.find { it.isEmpty }
        assert(emptyFileInfo != null) { "Should detect empty file" }
    }

    @Test
    fun testAnalyzeNonExistentStubs(@TempDir tempDir: Path) {
        val nonExistent = tempDir.resolve("nonexistent")

        val result = analyzer.analyzeStubs(listOf(nonExistent), "app", "debug")

        assert(result.isEmpty == true) { "Should be empty" }
        assert(result.totalFiles == 0) { "Should have zero files" }
        assert(result.issues.any { it.contains("does not exist") }) { "Should report missing directory" }
    }

    @Test
    fun testExtractPackageAndClass(@TempDir tempDir: Path) {
        val stubDir = tempDir.resolve("stubs")
        Files.createDirectories(stubDir)

        val testFile = stubDir.resolve("Test.java")
        Files.writeString(testFile, """
            package com.example.test;

            import java.util.List;

            @Entity
            public class TestClass {
                public String field;
            }
        """.trimIndent())

        val result = analyzer.analyzeStubs(listOf(stubDir), "app", "debug")

        val fileInfo = result.files.firstOrNull()
        assert(fileInfo != null) { "Should have file info" }
        fileInfo?.let {
            assert(it.packageName == "com.example.test") { "Should extract package" }
            assert(it.className == "TestClass") { "Should extract class name" }
            assert(it.imports.contains("java.util.List")) { "Should extract imports" }
            assert(it.annotations.contains("Entity")) { "Should extract annotations" }
        }
    }
}