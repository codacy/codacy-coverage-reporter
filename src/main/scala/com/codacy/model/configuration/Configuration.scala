package com.codacy.model.configuration

import java.io.File
import scala.util.matching.Regex
import com.codacy.api.OrganizationProvider
import com.codacy.api.client.RequestTimeout
import com.codacy.parsers.CoverageParser
import com.codacy.plugins.api.languages.{Language, Languages}

sealed trait Configuration {
  def baseConfig: BaseConfig
}

case class ReportConfig(
    baseConfig: BaseConfig,
    languageOpt: Option[String],
    forceLanguage: Boolean,
    coverageReports: List[File],
    partial: Boolean,
    prefix: String,
    forceCoverageParser: Option[CoverageParser]
) extends Configuration {

  lazy val language: Option[Language] = languageOpt.flatMap(Languages.fromName)
}

case class FinalConfig(baseConfig: BaseConfig) extends Configuration

sealed trait AuthenticationConfig

case class ProjectTokenAuthenticationConfig(projectToken: String) extends AuthenticationConfig

case class ApiTokenAuthenticationConfig(
    apiToken: String,
    organizationProvider: OrganizationProvider.Value,
    username: String,
    projectName: String
) extends AuthenticationConfig

case class BaseConfig(
    authentication: AuthenticationConfig,
    codacyApiBaseUrl: String,
    commitUUID: Option[CommitUUID],
    debug: Boolean,
    timeout: RequestTimeout,
    sleepTime: Int,
    numRetries: Int,
    skipSslVerification: Boolean
)

sealed trait CommitUUID extends Any {
  def value: String
}

object CommitUUID {
  private val regex: Regex = "[0-9a-fA-F]{40}|[0-9a-fA-F]{64}".r

  /** Either creates a [[CommitUUID]], if `commitUUID` is valid, or returns an error string, to display to the user. */
  def fromString(commitUUID: String): Either[String, CommitUUID] =
    if (regex.matches(commitUUID)) {
      Right(CommitUUIDImpl(commitUUID))
    } else {
      Left("Commit SHA isn't valid. Make sure it is a full commit hash in hexadecimal characters.")
    }

  /** Commit UUID class that guarantees it contains a valid commit SHA, since it can only be instantiated via
    * [[fromString()]] */
  private[CommitUUID] case class CommitUUIDImpl(value: String) extends AnyVal with CommitUUID
}
