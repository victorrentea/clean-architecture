/*
 * Package dependencies of the clean-application Maven module, as a C4 model (Structurizr DSL, https://docs.structurizr.com/dsl).
 * - each component is one Java package: its technology field is the exact package name
 * - each "a -> b" means "some class in package a uses a class in package b"
 * Kept true by PackageC4ModelTest: a missing component/arrow, or an arrow that no longer exists in code, fails the build.
 * The same test renders every view below into adoc/packages-<view key>.svg.
 *
 * Unlike a hand-drawn diagram, the model is written ONCE and the views below pick slices of it.
 */
workspace "Clean Architecture" "Package dependencies of clean-application" {

  !identifiers hierarchical

  model {
    system = softwareSystem "clean-architecture" {
      app = container "clean-application" "Spring Boot app" "Java" {
        root = component "root" "Spring Boot app, generated ApiClient" "victor.training.clean"
        auth = component "auth" "" "victor.training.clean.auth"
        vsa = component "vsa" "Vertical Slice experiments" "victor.training.clean.vsa"
        infra = component "infra" "Adapters to external systems" "victor.training.clean.infra"

        group "application layer" {
          application = component "application" "" "victor.training.clean.application"
          controller = component "controller" "" "victor.training.clean.application.controller"
          consumer = component "consumer" "" "victor.training.clean.application.consumer"
          appService = component "application.service" "" "victor.training.clean.application.service"
          mapper = component "mapper" "" "victor.training.clean.application.mapper"
          dto = component "dto" "" "victor.training.clean.application.dto"
          spring = component "spring" "" "victor.training.clean.application.spring"
        }

        group "domain layer" {
          domain = component "domain" "" "victor.training.clean.domain" "Domain"
          domainService = component "domain.service" "" "victor.training.clean.domain.service" "Domain"
          repo = component "repo" "" "victor.training.clean.domain.repo" "Domain"
          model = component "model" "" "victor.training.clean.domain.model" "Domain"
        }

        root -> auth

        controller -> dto
        controller -> appService
        controller -> model
        controller -> repo

        appService -> application
        appService -> dto
        appService -> model
        appService -> repo
        appService -> domainService

        mapper -> dto
        mapper -> model

        dto -> model

        spring -> domain
        spring -> model
        spring -> repo

        domainService -> model

        repo -> model
        # points against the Clean Architecture direction: the domain must not depend outward
        repo -> dto "" "" "Violation"

        infra -> root
        infra -> model
        infra -> domainService "implements port"

        vsa -> model
        vsa -> repo
      }
    }
  }

  views {
    properties {
      "c4plantuml.tags" "true"
      "c4plantuml.legend" "false"
    }

    component system.app "all" "Every package and every dependency: the spaghetti" {
      include *
      autoLayout tb
    }

    component system.app "domain" "Only the arrows entering or leaving the domain layer" {
      # the domain packages, plus every package that uses them or is used by them
      include "element.tag==Domain"
      include "->element.tag==Domain->"
      # ...then drop the arrows that do not cross the domain boundary: those outside it, and those inside it
      exclude "relationship.source==element.tag!=Domain && relationship.destination==element.tag!=Domain"
      exclude "relationship.source==element.tag==Domain && relationship.destination==element.tag==Domain"
      autoLayout tb
    }

    styles {
      element "Element" {
        background #85bbf0
        color #000000
      }
      relationship "Relationship" {
        color #666666
        style solid
      }
      element "Domain" {
        background #f5d76e
        color #000000
      }
      relationship "Violation" {
        color #ff0000
      }
    }

  }
}
