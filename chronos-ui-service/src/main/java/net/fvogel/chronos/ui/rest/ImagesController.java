package net.fvogel.chronos.ui.rest;

import net.fvogel.chronos.commons.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.util.concurrent.ThreadLocalRandom;

@RestController
@RequestMapping("/api/ui/images")
public class ImagesController {

    private final File imageDirectory;

    public ImagesController(@Value("${app.image.path}") String imagePath) {
        this.imageDirectory = new File(imagePath);
    }

    /**
     * Controller with a fixed name to return a deliberately random image on
     * every request.
     * <p>
     * TODO: Add some form of limited caching of files (e.g. only 200 images per day)
     *
     * @return A random JPEG from the image directory, streamed from disk
     * @throws NotFoundException if the directory doesn't exist or holds no JPEG
     */
    @GetMapping(path = "/jumbotron.jpg", produces = MediaType.IMAGE_JPEG_VALUE)
    public Resource getRandomJumbotronImage() {
        File[] images = imageDirectory.listFiles((dir, name) -> name.toLowerCase().endsWith(".jpg"));
        if (images == null || images.length == 0) {
            throw new NotFoundException("No jumbotron image available");
        }
        return new FileSystemResource(images[ThreadLocalRandom.current().nextInt(images.length)]);
    }
}
