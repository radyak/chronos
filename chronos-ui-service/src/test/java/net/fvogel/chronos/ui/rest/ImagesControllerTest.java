package net.fvogel.chronos.ui.rest;

import net.fvogel.chronos.commons.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImagesControllerTest {

    @TempDir
    Path imageDirectory;

    @Test
    void returnsJpegFromDirectory() throws Exception {
        Files.write(imageDirectory.resolve("forum.JPG"), new byte[]{1, 2, 3});
        Files.writeString(imageDirectory.resolve("notes.txt"), "not an image");

        var image = new ImagesController(imageDirectory.toString()).getRandomJumbotronImage();

        assertThat(image.getFilename()).isEqualTo("forum.JPG");
        assertThat(image.getContentAsByteArray()).containsExactly(1, 2, 3);
    }

    @Test
    void emptyDirectoryIsNotFound() throws Exception {
        // Used to fail with Random.nextInt(0) -> 500
        Files.writeString(imageDirectory.resolve("notes.txt"), "not an image");

        assertThatThrownBy(() -> new ImagesController(imageDirectory.toString()).getRandomJumbotronImage())
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void missingDirectoryIsNotFound() {
        // Used to fail with a NullPointerException -> 500 (the assert is off in production)
        assertThatThrownBy(() -> new ImagesController(imageDirectory.resolve("missing").toString()).getRandomJumbotronImage())
                .isInstanceOf(NotFoundException.class);
    }
}
