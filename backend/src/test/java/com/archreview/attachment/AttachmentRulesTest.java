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
        assertThat(AttachmentService.contentTypeFor("arch.vsdx")).isEqualTo("application/vnd.ms-visio.drawing");
    }

    @Test
    void scriptsAndUnknownTypesAreRefused() {
        assertThatThrownBy(() -> AttachmentService.contentTypeFor("payload.html")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> AttachmentService.contentTypeFor("diagram.svg")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> AttachmentService.contentTypeFor("noextension")).isInstanceOf(BadRequestException.class);
    }
}
