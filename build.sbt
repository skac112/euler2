import sbtcrossproject.CrossPlugin.autoImport.{crossProject, CrossType}

ThisBuild / scalaVersion := "3.3.0"
ThisBuild / version := "2.2.0"
ThisBuild / publish / skip := true

val sharedSettings = Seq(
  publish / skip := false,
  name := "euler",
  version := "2.2.0",
  organization := "io.github.skac112",
  scalaVersion := "3.3.0",
  libraryDependencies += "org.typelevel" %%% "cats-core" % "2.10.0",
  libraryDependencies += "com.lihaoyi" %%% "utest" % "0.8.2" % "test",
  testFrameworks += new TestFramework("utest.runner.Framework")
)

val jvmSettings = Seq(
)

val jsSettings = Seq(
)

lazy val euler = crossProject(JSPlatform, JVMPlatform)
  .crossType(CrossType.Full)
  .in(file("."))
  .settings(sharedSettings)
  .jsSettings(jsSettings) // defined in sbt-scalajs-crossproject
  .jvmSettings(jvmSettings)

lazy val eulerJVM = euler.jvm
lazy val eulerJS = euler.js

ThisBuild / organization := "io.github.skac112"
ThisBuild / organizationName := "skac112"
ThisBuild / organizationHomepage := Some(url("https://github.com/skac112/euler2"))

ThisBuild / scmInfo := Some(
  ScmInfo(
    url("https://github.com/skac112/euler2"),
    "scm:git:https://github.com/skac112/euler2.git",
    Some("scm:git:https://github.com/skac112/euler2.git")
  )
)
ThisBuild / developers := List(
  Developer(
    id    = "skac112",
    name  = "Sławek Kacprzykowski",
    email = "skac@poczta.fm",
    url   = url("https://github.com/skac112")
  )
)

ThisBuild / description := "Scala library for graphs (nodes connected by edges)."
ThisBuild / versionScheme := Some("early-semver")
ThisBuild / licenses := List("Apache-2.0" -> new URL("https://www.apache.org/licenses/LICENSE-2.0.txt"))
ThisBuild / homepage := Some(url("https://github.com/skac112/euler2"))

// Remove all additional repository other than Maven Central from POM
ThisBuild / pomIncludeRepository := { _ => false }
ThisBuild / publishMavenStyle := true
ThisBuild / publishTo := {
  val centralSnapshots = "https://central.sonatype.com/repository/maven-snapshots/"
  if (isSnapshot.value) Some("central-snapshots" at centralSnapshots)
  else localStaging.value
}