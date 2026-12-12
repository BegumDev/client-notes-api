Feature: Client Engagement Notes Lifecycle on QA
  As a client-facing engineer
  I want to create, query, update, and delete engagement notes against the deployed QA service
  So that client handoffs and blockers are reliably tracked end-to-end

  Scenario: Full lifecycle of a client engagement note
    Given the QA API service is healthy and reachable
    When I create a "BLOCKER" engagement note for client "BDD-QA-CLIENT" by "Begum" with summary "Awaiting VPN firewall rule"
    Then the response status code should be 201
    When I retrieve engagement notes for client "BDD-QA-CLIENT" filtered by status "BLOCKER"
    Then the response status code should be 200
    And the returned list should contain at least 1 note with summary "Awaiting VPN firewall rule"
    When I update the created note status to "RESOLVED" with summary "VPN firewall rule verified"
    Then the response status code should be 200
    When I delete the created engagement note
    Then the response status code should be 204
