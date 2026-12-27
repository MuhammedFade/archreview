package com.archreview.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.archreview.common.BadRequestException;
import org.junit.jupiter.api.Test;

class AttachmentRulesTest {

    @Test
    void pathsAndHeaderBreakingCharactersAreStripped() {
        assertThat(AttachmentService.cleanName("C:\\Users\\me\\diagram.pdf")).isEqualTo("diagram.pdf");
        assertThat(AttachmentService.cleanName("../../etc/passwd.txt")).isEqualTo("passwd.txt");
        assertThat(AttachmentService.cleanName("a\"b\r\n.png")).isEqualTo("ab.png");
    }

    @Test
    void contentTypeComesFromTheExtensionNotTheClient() {
        assertThat(AttachmentService.contentTypeFor("Diagram.PNG")).isEqualTo("image/png");
        assertThat(AttachmentService.contentTypeFor("arch.jpeg")).isEqualTo("image/jpeg");
        assertThat(AttachmentService.contentTypeFor("arch.pdf")).isEqualTo("application/pdf");
    }

    @Test
    void onlyPdfPngAndJpgDiagramsAreAccepted() {
        for (String name : new String[] {"arch.vsdx", "notes.txt", "spec.docx", "deck.pptx", "sheet.xlsx", "readme.md"}) {
            assertThatThrownBy(() -> AttachmentService.contentTypeFor(name))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessage("Attach the diagram as a PDF, PNG or JPG file.");
        }
    }

    @Test
    void theContentHasToMatchTheExtension() {
        AttachmentService.checkContent("a.pdf", "application/pdf", "%PDF-1.7 rest".getBytes());
        AttachmentService.checkContent("a.png", "image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
        AttachmentService.checkContent("a.jpg", "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0});
        assertThatThrownBy(() -> AttachmentService.checkContent("renamed.pdf", "application/pdf", "PK\u0003\u0004word".getBytes()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("isn't a real PDF, PNG or JPG");
        assertThatThrownBy(() -> AttachmentService.checkContent("tiny.png", "image/png", new byte[] {(byte) 0x89}))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void scriptsAndUnknownTypesAreRefused() {
        assertThatThrownBy(() -> AttachmentService.contentTypeFor("payload.html")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> AttachmentService.contentTypeFor("diagram.svg")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> AttachmentService.contentTypeFor("noextension")).isInstanceOf(BadRequestException.class);
    }
}
