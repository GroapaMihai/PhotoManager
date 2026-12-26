package org.bitwise.strategy.impl;

import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.parser.mp4.MP4Parser;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.sax.BodyContentHandler;
import org.bitwise.model.PhotoInfo;
import org.bitwise.strategy.PhotoInfoStrategy;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.SimpleDateFormat;
import java.util.Date;

@Service
public class VideoInfoDateTakenStrategy implements PhotoInfoStrategy {
    private static final String MP4_FILE_TYPE = "video/mp4";

    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");

    @Override
    public PhotoInfo extractPhotoInfoFromFile(Path filePath, BasicFileAttributes attrs) {
        File videoFile = filePath.toFile();

        try (InputStream stream = new FileInputStream(videoFile)) {
            Parser parser = new MP4Parser();
            Metadata metadata = new Metadata();
            BodyContentHandler handler = new BodyContentHandler();
            ParseContext context = new ParseContext();
            parser.parse(stream, handler, metadata, context);

            String contentType = metadata.get("Content-Type");

            if (MP4_FILE_TYPE.equals(contentType)) {
                String dateTaken = metadata.get("date");

                if (dateTaken != null) {
                    // Convert string date to Date object if needed
                    Date date = dateFormat.parse(dateTaken);
                    System.out.println("Date Taken: " + date);
                }
            }
        } catch (Exception e) {
            return null;
        }

        return null;
    }
}
