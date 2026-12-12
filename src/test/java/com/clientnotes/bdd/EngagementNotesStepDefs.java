package com.clientnotes.bdd;

import io.cucumber.java.Before;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

public class EngagementNotesStepDefs {

    private Response lastResponse;
    private Long createdNoteId;
    private String uniqueClientCode;

    @Before
    public void configureBaseUri() {
        String baseUrl = System.getProperty("qa.base.url", "http://localhost:8085");
        RestAssured.baseURI = baseUrl;
        uniqueClientCode = "BDD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    @Given("the QA API service is healthy and reachable")
    public void theQaApiServiceIsHealthyAndReachable() {
        given()
        .when()
            .get("/q/health/ready")
        .then()
            .statusCode(200)
            .body("status", equalTo("UP"));
    }

    @When("I create a {string} engagement note for client {string} by {string} with summary {string}")
    public void iCreateAnEngagementNote(String status, String clientPrefix, String author, String summary) {
        String clientCode = clientPrefix + "-" + uniqueClientCode;
        String payload = String.format("""
            {
              "clientCode": "%s",
              "author": "%s",
              "status": "%s",
              "summary": "%s"
            }
            """, clientCode, author, status, summary);

        lastResponse = given()
                .contentType(ContentType.JSON)
                .body(payload)
            .when()
                .post("/api/v1/notes");

        if (lastResponse.statusCode() == 201) {
            Integer id = lastResponse.jsonPath().get("id");
            createdNoteId = id.longValue();
        }
    }

    @When("I retrieve engagement notes for client {string} filtered by status {string}")
    public void iRetrieveEngagementNotesFilteredByStatus(String clientPrefix, String status) {
        String clientCode = clientPrefix + "-" + uniqueClientCode;
        lastResponse = given()
                .queryParam("status", status)
            .when()
                .get("/api/v1/notes/" + clientCode);
    }

    @And("the returned list should contain at least 1 note with summary {string}")
    public void theReturnedListShouldContainNoteWithSummary(String expectedSummary) {
        lastResponse.then()
            .body("size()", greaterThanOrEqualTo(1))
            .body("summary", hasItem(expectedSummary));
    }

    @When("I update the created note status to {string} with summary {string}")
    public void iUpdateTheCreatedNote(String newStatus, String newSummary) {
        String payload = String.format("""
            {
              "status": "%s",
              "summary": "%s"
            }
            """, newStatus, newSummary);

        lastResponse = given()
                .contentType(ContentType.JSON)
                .body(payload)
            .when()
                .put("/api/v1/notes/" + createdNoteId);
    }

    @When("I delete the created engagement note")
    public void iDeleteTheCreatedEngagementNote() {
        lastResponse = given()
            .when()
                .delete("/api/v1/notes/" + createdNoteId);
    }

    @Then("the response status code should be {int}")
    public void theResponseStatusCodeShouldBe(int expectedStatus) {
        lastResponse.then().statusCode(expectedStatus);
    }
}
