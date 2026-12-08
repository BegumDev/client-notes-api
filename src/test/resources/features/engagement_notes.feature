@qa
Feature: Client Engagement Notes QA Acceptance
  As a consultant using the Client Notes API in QA
  I want to create, retrieve, and delete client engagement notes
  So that we verify end-to-end persistence and API contract before Live release

  Scenario: Create, retrieve, and clean up a client engagement note in QA
    Given the Client Notes API is healthy in the target environment
    When I create a note for client "BDD-QA-CLIENT" by "QA Automation" with summary "Automated BDD acceptance verification"
    Then the API should respond with status 201
    And retrieving notes for client "BDD-QA-CLIENT" should contain summary "Automated BDD acceptance verification"
    When I delete the created engagement note
    Then the API should respond with status 204
