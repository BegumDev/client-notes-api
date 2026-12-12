package com.clientnotes.resource;

import com.clientnotes.model.EngagementNote;
import com.clientnotes.model.NoteStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EngagementNoteResourceUnitTest {

    private final EngagementNoteResource resource = new EngagementNoteResource();

    @Test
    void createRejectsMissingOrBlankRequiredFields() throws Exception {
        assertEquals(400, resource.createNote(null).getStatus());
        assertEquals(400, resource.createNote(new EngagementNote()).getStatus());

        EngagementNote missingAuthor = new EngagementNote();
        missingAuthor.clientCode = "ACME";
        missingAuthor.summary = "An engagement update";
        assertEquals(400, resource.createNote(missingAuthor).getStatus());

        EngagementNote blankSummary = new EngagementNote();
        blankSummary.clientCode = "ACME";
        blankSummary.author = "Engineer";
        blankSummary.summary = "  ";
        assertEquals(400, resource.createNote(blankSummary).getStatus());
    }

    @Test
    void getRejectsUnknownStatusWithoutCallingRepository() throws Exception {
        assertEquals(400, resource.getClientNotes("ACME", "unknown").getStatus());
    }

    @Test
    void updateRejectsMissingStatusOrSummaryWithoutCallingRepository() throws Exception {
        assertEquals(400, resource.updateNote(1, new EngagementNote()).getStatus());

        EngagementNote missingSummary = new EngagementNote();
        missingSummary.status = NoteStatus.BLOCKER;
        assertEquals(400, resource.updateNote(1, missingSummary).getStatus());
    }
}
