package com.archreview.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.archreview.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

class DiagramUploadIT extends IntegrationTest {

    private ResultActions upload(String token, long id, String name, byte[] data) throws Exception {
        return mvc.perform(multipart("/api/requests/" + id + "/attachments")
                .file(new MockMultipartFile("file", name, "application/pdf", data))
                .header("Authorization", "Bearer " + token));
    }

    @Test
    void acceptsPdfPngAndJpgDiagrams() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        long id = createRequest(alex, "Diagrams", "INTERNAL");
        attach(alex, id, "architecture.pdf").andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("application/pdf"));
        attach(alex, id, "data-flow.png").andExpect(status().isCreated());
        attach(alex, id, "whiteboard.JPG").andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/jpeg"));
        attach(alex, id, "photo.jpeg").andExpect(status().isCreated());
    }

    @Test
    void refusesOtherTypesWithAClearMessage() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        long id = createRequest(alex, "Diagrams", "INTERNAL");
        for (String name : new String[] {"architecture.vsdx", "notes.docx", "diagram.svg", "readme.txt"}) {
            upload(alex, id, name, "%PDF-1.4".getBytes()).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("Attach the diagram as a PDF, PNG or JPG file."));
        }
    }

    @Test
    void refusesAFileRenamedToLookLikeAPdf() throws Exception {
        String alex = tokenFor("alex@example.com", Role.SUBMITTER);
        long id = createRequest(alex, "Diagrams", "INTERNAL");
        upload(alex, id, "renamed.pdf", "PK\u0003\u0004 a Word file".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("isn't a real PDF, PNG or JPG")));
        getAs(alex, "/api/requests/" + id).andExpect(jsonPath("$.attachments.length()").value(0));
    }
}
