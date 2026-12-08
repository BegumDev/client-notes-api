package com.clientnotes.bdd;

import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

import java.util.Map;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class EngagementNoteSteps {

    private Response response;
    private Integer createdNoteId;

    private String baseUrl() {
        return System.getProperty("qa.base.url", System.getenv().getOrDefault("QA_BASE_URL", "http://16.16.107.253:30082"));
    }

    @Given("the Client Notes API is healthy in the target environment")
    public void verifyApiHealth() {
        RestAssured.given()
                .baseUri(baseUrl())
                .when()
                .get("/q/health/ready")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"));
    }

    @When("I create a note for client {string} by {string} with summary {string}")
    public void createNote(String clientCode, String author, String summary) {
        response = RestAssured.given()
                .baseUri(baseUrl())
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "clientCode", clientCode,
                        "author", author,
                        "summary", summary
                ))
                .when()
                .post("/api/v1/notes");

        if (response.statusCode() == 201) {
            createdNoteId = response.jsonPath().getInt("id");
        }
    }

    @Then("the API should respond with status {int}")
    public void verifyStatus(int expectedStatus) {
        response.then().statusCode(expectedStatus);
    }

    @And("retrieving notes for client {string} should contain summary {string}")
    public void verifyNoteRetrieved(String clientCode, String expectedSummary) {
        RestAssured.given()
                .baseUri(baseUrl())
                .when()
                .get("/api/v1/notes/{clientCode}", clientCode)
                .then()
                .statusCode(200)
                .body("summary", hasItem(expectedSummary));
    }

    @When("I delete the created engagement note")
    public void deleteCreatedNote() {
        assertNotNull(createdNoteId, "Expected createdNoteId to be captured from POST response");
        response = RestAssured.given()
                .baseUri(baseUrl())
                .when()
                .delete("/api/v1/notes/{id}", createdNoteId);
    }
}
