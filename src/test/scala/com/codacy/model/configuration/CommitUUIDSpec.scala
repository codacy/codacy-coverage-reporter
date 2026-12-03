package com.codacy.model.configuration

import org.scalatest.EitherValues
import org.scalatest.wordspec.AnyWordSpec
import org.scalatest.matchers.should.Matchers

class CommitUUIDSpec extends AnyWordSpec with Matchers with EitherValues {
  "fromString" should {
    "accept a 40-character hex SHA-1" in {
      val sha1 = "ce280928adbdc852b8eefb0c57cf400f5f95db01"

      CommitUUID.fromString(sha1).value.value shouldBe sha1
    }

    "accept a 64-character hex SHA-256" in {
      val sha256 = "ce280928adbdc852b8eefb0c57cf400f5f95db01ce280928adbdc852b8eefb0c"

      CommitUUID.fromString(sha256).value.value shouldBe sha256
    }

    "reject hex strings that are neither 40 nor 64 characters" in {
      val sha39 = "ce280928adbdc852b8eefb0c57cf400f5f95db0"
      val sha41 = "ce280928adbdc852b8eefb0c57cf400f5f95db012"
      val sha63 = "ce280928adbdc852b8eefb0c57cf400f5f95db01ce280928adbdc852b8eefb0"
      val sha65 = "ce280928adbdc852b8eefb0c57cf400f5f95db01ce280928adbdc852b8eefb0c1"

      CommitUUID.fromString(sha39) shouldBe Symbol("left")
      CommitUUID.fromString(sha41) shouldBe Symbol("left")
      CommitUUID.fromString(sha63) shouldBe Symbol("left")
      CommitUUID.fromString(sha65) shouldBe Symbol("left")
    }

    "reject 40 and 64 characters that are not all hex" in {
      val nonHex40 = "40 random characters that are not hexa!!"
      val nonHex64 = "ce280928adbdc852b8eefb0c57cf400f5f95db01ce280928adbdc852b8eefb0g"

      CommitUUID.fromString(nonHex40) shouldBe Symbol("left")
      CommitUUID.fromString(nonHex64) shouldBe Symbol("left")
    }

    "return an error that does not require 40 characters" in {
      val invalidSha = "not-a-sha"

      CommitUUID.fromString(invalidSha).left.value should not include "40"
    }
  }
}
