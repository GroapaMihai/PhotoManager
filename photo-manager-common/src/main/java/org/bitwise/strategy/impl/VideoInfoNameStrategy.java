package org.bitwise.strategy.impl;

import org.bitwise.config.PhotoManagerConfig;
import org.bitwise.model.PhotoInfo;
import org.bitwise.strategy.PhotoInfoStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Calendar;
import java.util.Date;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class VideoInfoNameStrategy implements PhotoInfoStrategy {
    private static final Logger LOGGER = LoggerFactory.getLogger(VideoInfoNameStrategy.class);

    private final PhotoManagerConfig photoManagerConfig;

    @Autowired
    public VideoInfoNameStrategy(PhotoManagerConfig photoManagerConfig) {
        this.photoManagerConfig = photoManagerConfig;
    }

    @Override
    public PhotoInfo extractPhotoInfoFromFile(Path filePath, BasicFileAttributes attrs) {
        double fileSizeInMB = (double) attrs.size() / (1024 * 1024);
        String fileName = filePath.getFileName().toString();
        Date dateTaken = extractDateFromFileName(fileName);

        return dateTaken == null ? null : PhotoInfo.builder()
                .filePath(filePath.toString())
                .size(fileSizeInMB)
                .dateTaken(dateTaken)
                .strategy(this)
                .build();
    }

    private Date extractDateFromFileName(String fileName) {
        for (String nameRegex : photoManagerConfig.getVideoNameRegexList()) {
            Pattern pattern = Pattern.compile(nameRegex);
            Matcher matcher = pattern.matcher(fileName);

            if (matcher.matches()) {
                int year = Integer.parseInt(matcher.group(1));
                int month = Integer.parseInt(matcher.group(2));
                int day = Integer.parseInt(matcher.group(3));

                Calendar calendar = Calendar.getInstance();
                calendar.clear();
                calendar.set(year, month - 1, day, 0, 0, 0); // Month is 0-based in Calendar

                // Optional time-of-day groups (hour, minute, second, millisecond)
                if (matcher.groupCount() >= 6) {
                    int hour = Integer.parseInt(matcher.group(4));
                    int minute = Integer.parseInt(matcher.group(5));
                    int second = Integer.parseInt(matcher.group(6));

                    calendar.set(Calendar.HOUR_OF_DAY, hour);
                    calendar.set(Calendar.MINUTE, minute);
                    calendar.set(Calendar.SECOND, second);

                    if (matcher.groupCount() >= 7) {
                        int millisecond = Integer.parseInt(matcher.group(7));

                        calendar.set(Calendar.MILLISECOND, millisecond);
                    }
                }

                return calendar.getTime();
            }
        }

        LOGGER.info("File name " + fileName + " does not match any video regex");

        return null;
    }

    @Override
    public String toString() {
        return this.getClass().getSimpleName();
    }
}
