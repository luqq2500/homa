package com.homa.provider.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class SecretBoxTest {

    private final SecretBox box = new SecretBox(ProviderDatabase.MASTER_KEY);

    @Test
    void aSecretComesBackAsItWentIn() {
        assertThat(box.decrypt(box.encrypt("800101141234"))).isEqualTo("800101141234");
    }

    @Test
    void theSameSecretNeverEncryptsToTheSameText() {
        assertThat(box.encrypt("800101141234")).isNotEqualTo(box.encrypt("800101141234"));
    }

    @Test
    void theEncryptedTextDoesNotContainTheSecret() {
        assertThat(box.encrypt("800101141234")).doesNotContain("800101141234");
        assertThat(new String(Base64.getDecoder().decode(box.encrypt("800101141234")))).doesNotContain("800101141234");
    }

    @Test
    void aChangedTextIsRefused() {
        byte[] bytes = Base64.getDecoder().decode(box.encrypt("800101141234"));
        bytes[bytes.length - 1] ^= 1;

        assertThatThrownBy(() -> box.decrypt(Base64.getEncoder().encodeToString(bytes)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("the text was changed or the key is wrong");
    }

    @Test
    void aTextEncryptedUnderAnotherKeyIsRefused() {
        SecretBox other = new SecretBox(Base64.getEncoder().encodeToString("ZYXWVUTSRQPONMLKJIHGFEDCBA987654".getBytes()));

        assertThatThrownBy(() -> box.decrypt(other.encrypt("800101141234"))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theLookupHashIsStableAndTellsSecretsApart() {
        assertThat(box.lookupHash("800101141234")).isEqualTo(box.lookupHash("800101141234"));
        assertThat(box.lookupHash("800101141234")).isNotEqualTo(box.lookupHash("800101141235"));
        assertThat(box.lookupHash("800101141234")).hasSize(64).doesNotContain("800101141234");
    }

    @Test
    void theLookupHashDependsOnTheKey() {
        SecretBox other = new SecretBox(Base64.getEncoder().encodeToString("ZYXWVUTSRQPONMLKJIHGFEDCBA987654".getBytes()));

        assertThat(other.lookupHash("800101141234")).isNotEqualTo(box.lookupHash("800101141234"));
    }

    @Test
    void aMasterKeyShorterThan32BytesIsRefused() {
        assertThatThrownBy(() -> new SecretBox(Base64.getEncoder().encodeToString("short".getBytes())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The master key needs at least 32 bytes");
        new SecretBox(Base64.getEncoder().encodeToString(new byte[32]));
    }
}
