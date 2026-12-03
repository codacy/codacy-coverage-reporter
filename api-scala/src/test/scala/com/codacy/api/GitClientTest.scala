package com.codacy.api

import com.codacy.api.helpers.vcs.GitClient
import java.io.{ByteArrayInputStream, File}
import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Paths}
import org.scalatest.matchers.should.Matchers
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.OptionValues._
import org.scalatest.TryValues._
import scala.sys.process.Process

class GitClientTest extends AnyFlatSpec with Matchers {

  "GitClient" should "latestCommitUuid" in {

    val file = Paths.get("").toAbsolutePath.toFile

    val latest: Option[String] = new GitClient(file).latestCommitUuid()

    latest shouldNot be(None)

    latest.value shouldNot be(Symbol("empty"))
  }

  it should "read the latest commit and its files from a SHA-256 repository" in {
    val repoDir = Files.createTempDirectory("sha256-repo").toFile
    val trackedFile = "src/Main.scala"
    val authorName = "Sha Author"
    val authorEmail = "sha@example.com"
    initSha256Repo(repoDir, trackedFile, authorName, authorEmail)
    val headSha = Process(Seq("git", "rev-parse", "HEAD"), repoDir).!!.trim

    val client = new GitClient(repoDir)
    val commitInfo = client.latestCommitInfo.success.value

    headSha should have length 64
    commitInfo.uuid shouldBe headSha
    commitInfo.authorName shouldBe authorName
    commitInfo.authorEmail shouldBe authorEmail
    client.getRepositoryFileNames(headSha).success.value shouldBe Seq(trackedFile)
  }

  it should "list every repository file from a subdirectory of a SHA-256 repository" in {
    val repoDir = Files.createTempDirectory("sha256-repo").toFile
    val trackedFile = "src/Main.scala"
    initSha256Repo(repoDir, trackedFile, "Sha Author", "sha@example.com")
    val headSha = Process(Seq("git", "rev-parse", "HEAD"), repoDir).!!.trim
    val subDir = new File(repoDir, "src")

    new GitClient(subDir).getRepositoryFileNames(headSha).success.value shouldBe Seq(trackedFile)
    new GitClient(subDir).latestCommitUuid().value shouldBe headSha
  }

  it should "keep carriage returns and non-ASCII characters in SHA-256 repository file names" in {
    val repoDir = Files.createTempDirectory("sha256-repo").toFile
    val trackedFile = "src/Ação\rMain.scala"
    initSha256Repo(repoDir, "README.md", "Sha Author", "sha@example.com")
    // Through git's stdin: without a UTF-8 locale the JVM can't create this path on disk.
    val blobSha = Process(Seq("git", "hash-object", "-w", "--stdin"), repoDir)
      .#<(new ByteArrayInputStream("content".getBytes))
      .!!
      .trim
    val indexInfo = s"100644 blob $blobSha\t$trackedFile\u0000".getBytes(StandardCharsets.UTF_8)
    Process(Seq("git", "rm", "-q", "--cached", "README.md"), repoDir).!!
    Process(Seq("git", "update-index", "-z", "--index-info"), repoDir).#<(new ByteArrayInputStream(indexInfo)).!!
    Process(
      Seq("git", "-c", "user.name=a", "-c", "user.email=a@b", "-c", "commit.gpgsign=false", "commit", "-qm", "rename"),
      repoDir
    ).!!
    val headSha = Process(Seq("git", "rev-parse", "HEAD"), repoDir).!!.trim

    new GitClient(repoDir).getRepositoryFileNames(headSha).success.value shouldBe Seq(trackedFile)
  }

  it should "fail to list files for a commit missing from a SHA-256 repository" in {
    val repoDir = Files.createTempDirectory("sha256-repo").toFile
    initSha256Repo(repoDir, "README.md", "Sha Author", "sha@example.com")
    val missingSha = "a" * 64

    new GitClient(repoDir).getRepositoryFileNames(missingSha).isFailure shouldBe true
  }

  private def initSha256Repo(dir: File, trackedFile: String, authorName: String, authorEmail: String): Unit = {
    val file = new File(dir, trackedFile)
    file.getParentFile.mkdirs()
    Files.writeString(file.toPath, "content")
    Seq(
      Seq("git", "init", "--object-format=sha256"),
      Seq("git", "add", "."),
      Seq(
        "git",
        "-c",
        s"user.name=$authorName",
        "-c",
        s"user.email=$authorEmail",
        "-c",
        "commit.gpgsign=false",
        "commit",
        "-m",
        "init"
      )
    ).foreach(cmd => Process(cmd, dir).!!)
  }
}
