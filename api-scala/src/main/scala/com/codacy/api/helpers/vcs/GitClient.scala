package com.codacy.api.helpers.vcs

import java.io.{ByteArrayOutputStream, File}
import java.nio.charset.StandardCharsets
import java.util.Date
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.{Repository, RepositoryBuilder}
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.treewalk.TreeWalk

import scala.collection.mutable.ListBuffer
import scala.jdk.CollectionConverters.*
import scala.sys.process.{Process, ProcessLogger}
import scala.util.Try

case class CommitInfo(uuid: String, authorName: String, authorEmail: String, date: Date)

class GitClient(workDirectory: File) {

  val repositoryTry: Try[Repository] = Try(new RepositoryBuilder().findGitDir(workDirectory).readEnvironment().build())

  val repository: Option[Repository] = repositoryTry.toOption

  def latestCommitUuid(): Option[String] =
    latestCommitInfo.toOption.map(_.uuid).filter(_.trim.nonEmpty)

  def latestCommitInfo: Try[CommitInfo] = {
    repositoryTry
      .map { rep =>
        val git = new Git(rep)
        val headRev = git.log().setMaxCount(1).call().asScala.head
        val authorIdent = headRev.getAuthorIdent

        CommitInfo(headRev.getName, authorIdent.getName, authorIdent.getEmailAddress, authorIdent.getWhen)
      }
      .orElse(
        gitCli("log", "-1", "--no-show-signature", "--format=%H%n%an%n%ae%n%at").map(_.linesIterator.toList).collect {
          case List(uuid, name, email, epochSeconds) =>
            CommitInfo(uuid, name, email, new Date(epochSeconds.toLong * 1000))
        }
      )
  }

  def getRepositoryFileNames(commitSha: String): Try[Seq[String]] = {
    jgitRepositoryFileNames(commitSha)
      .orElse(
        gitCli("ls-tree", "-r", "--full-tree", "--name-only", "-z", commitSha)
          .map(_.split('\u0000').toSeq.filter(_.nonEmpty))
      )
  }

  private def gitCli(args: String*): Try[String] = Try {
    val out = new ByteArrayOutputStream
    val err = new StringBuilder
    val exitCode = (Process("git" +: args, workDirectory) #> out).!(ProcessLogger(_ => (), line => err.append(line)))
    if (exitCode != 0) throw new RuntimeException(s"git ${args.head} exited with $exitCode: $err")
    new String(out.toByteArray, StandardCharsets.UTF_8).stripLineEnd
  }

  private def jgitRepositoryFileNames(commitSha: String): Try[Seq[String]] = {
    repositoryTry.map { rep =>
      val git = new Git(rep)
      val repo = git.getRepository
      val commitId = repo.resolve(commitSha)
      val revWalk = new RevWalk(repo)
      val commit = revWalk.parseCommit(commitId)
      val tree = commit.getTree
      val treeWalk = new TreeWalk(repo)
      treeWalk.addTree(tree)
      treeWalk.setRecursive(true)

      val buffer = new ListBuffer[String]

      while (treeWalk.next) {
        buffer.addOne(treeWalk.getPathString)
      }
      buffer.toList
    }
  }

}
