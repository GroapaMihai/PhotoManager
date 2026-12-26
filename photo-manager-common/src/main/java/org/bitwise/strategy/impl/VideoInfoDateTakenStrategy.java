package org.bitwise.strategy.impl;

import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.parser.mp4.MP4Parser;
import org.apache.tika.sax.BodyContentHandler;
import org.bitwise.model.PhotoInfo;
import org.bitwise.strategy.PhotoInfoStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;

/**
 * Extracts the "date taken" for video files from the embedded container metadata
 * (the mp4 mvhd/tkhd creation time), which is the same value Windows Explorer
 * shows as "Media created" in a file's Details properties.
 */
@Service
public class VideoInfoDateTakenStrategy implements PhotoInfoStrategy {
    private static final Logger LOGGER = LoggerFactory.getLogger(VideoInfoDateTakenStrategy.class);

    private static final String MP4_FILE_TYPE = "video/mp4";

    // Some encoders leave the creation time unset, which Tika reports as the mp4 epoch (1904-01-01)
    private static final int UNSET_YEAR = 1904;

    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");

    @Override
    public PhotoInfo extractPhotoInfoFromFile(Path filePath, BasicFileAttributes attrs) {
        File videoFile = filePath.toFile();
        double fileSizeInMB = (double) attrs.size() / (1024 * 1024);

        try (InputStream stream = new FileInputStream(videoFile)) {
            Parser parser = new MP4Parser();
            Metadata metadata = new Metadata();
            BodyContentHandler handler = new BodyContentHandler();
            ParseContext context = new ParseContext();
            parser.parse(stream, handler, metadata, context);

            String contentType = metadata.get("Content-Type");

            if (!MP4_FILE_TYPE.equals(contentType)) {
                return null;
            }

            String dateTakenString = metadata.get(TikaCoreProperties.CREATED);
            Date dateTaken = parseDateTaken(dateTakenString);

            if (dateTaken == null) {
                return null;
            }

            return PhotoInfo.builder()
                    .filePath(filePath.toString())
                    .size(fileSizeInMB)
                    .dateTaken(dateTaken)
                    .strategy(this)
                    .build();
        } catch (Exception e) {
            LOGGER.warn("Could not extract video date taken metadata for {}: {}", filePath.getFileName(), e.getMessage());
        }

        return null;
    }

    private Date parseDateTaken(String dateTakenString) {
        if (dateTakenString == null) {
            return null;
        }

        try {
            Date dateTaken = dateFormat.parse(dateTakenString);
            Calendar calendar = Calendar.getInstance();
            calendar.setTime(dateTaken);

            if (calendar.get(Calendar.YEAR) <= UNSET_YEAR) {
                return null;
            }

            return dateTaken;
        } catch (ParseException e) {
            LOGGER.warn("Could not parse video date taken for string: {}", dateTakenString);
        }

        return null;
    }

    @Override
    public String toString() {
        return this.getClass().getSimpleName();
    }
}
