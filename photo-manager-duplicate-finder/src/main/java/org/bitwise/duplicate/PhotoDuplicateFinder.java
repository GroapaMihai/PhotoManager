package org.bitwise.duplicate;

import org.bitwise.config.PhotoDuplicateFinderConfig;
import org.bitwise.model.PhotoDuplicateKey;
import org.bitwise.model.PhotoInfo;
import org.bitwise.strategy.impl.PhotoInfoDateTakenStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PhotoDuplicateFinder {
    private static final Logger LOGGER = LoggerFactory.getLogger(PhotoDuplicateFinder.class);

    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy:MM:dd");

    private final PhotoDuplicateFinderConfig photoDuplicateFinderConfig;

    private final PhotoInfoDateTakenStrategy dateTakenStrategy;

    private final Map<PhotoDuplicateKey, List<PhotoInfo>> photoDuplicateMap;

    @Autowired
    public PhotoDuplicateFinder(PhotoDuplicateFinderConfig photoDuplicateFinderConfig,
                                PhotoInfoDateTakenStrategy dateTakenStrategy) {
        this.photoDuplicateFinderConfig = photoDuplicateFinderConfig;
        this.dateTakenStrategy = dateTakenStrategy;

        photoDuplicateMap = new HashMap<>();
    }

    @PostConstruct
    public void logConfigInfo() {
        LOGGER.info("Configuration: {}", photoDuplicateFinderConfig);
        LOGGER.info("Strategy: {}", dateTakenStrategy);
    }

    public void findDuplicates() throws IOException {
        Path inputDirectory = Paths.get(photoDuplicateFinderConfig.getInputPath());

        Files.walkFileTree(inputDirectory, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path filePath, BasicFileAttributes attrs) {
                if (attrs.isDirectory()) {
                    return FileVisitResult.CONTINUE;
                }

                if (!isValidExtension(filePath.getFileName().toString())) {
                    LOGGER.warn("Skipping file of unknown type: {}", filePath.getFileName());
                    return FileVisitResult.CONTINUE;
                }

                try {
                    processFile(filePath, attrs);
                } catch (Exception e) {
                    LOGGER.error("Skipping file {} due to error: {}", filePath.getFileName(), e.getMessage(), e);
                }

                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void processFile(Path filePath, BasicFileAttributes attrs) throws IOException {
        LOGGER.info("Processing file: " + filePath.getFileName());

        PhotoInfo photoInfo = dateTakenStrategy.extractPhotoInfoFromFile(filePath, attrs);

        if (photoInfo == null) {
            LOGGER.error("Could not extract photo info using {}", dateTakenStrategy);
        } else {
            LOGGER.info("Extracted photo info using {}: {}", dateTakenStrategy, photoInfo);

            String dateTakenString = dateFormat.format(photoInfo.getDateTaken());
            PhotoDuplicateKey photoDuplicateKey = new PhotoDuplicateKey(dateTakenString, photoInfo.getSize());
            List<PhotoInfo> photoInfoList;

            if (photoDuplicateMap.containsKey(photoDuplicateKey)) {
                photoInfoList = photoDuplicateMap.get(photoDuplicateKey);

                photoInfoList.add(photoInfo);
            } else {
                photoInfoList = new ArrayList<>();
                photoInfoList.add(photoInfo);

                photoDuplicateMap.put(photoDuplicateKey, photoInfoList);
            }
        }
    }

    public void printDuplicates() {
        LOGGER.info("[START] PHOTO DUPLICATES");

        int possiblePhotoDuplicatesCounter = 0;

        for (Map.Entry<PhotoDuplicateKey, List<PhotoInfo>> entry : photoDuplicateMap.entrySet()) {
            if (entry.getValue() == null || entry.getValue().size() < 2) {
                continue;
            }

            LOGGER.info("Found {} possible photo duplicates", entry.getValue().size());
            for (PhotoInfo photoInfo : entry.getValue()) {
                LOGGER.info("--- Photo " + photoInfo.getFilePath());
            }

            possiblePhotoDuplicatesCounter++;
        }

        LOGGER.info("[END] PHOTO DUPLICATES. {} POSSIBLE CASES", possiblePhotoDuplicatesCounter);
    }

    private String extractExtension(String fileName) {
        String fileExtension = null;
        int lastIndex = fileName.lastIndexOf('.');

        if (lastIndex > 0) {
            fileExtension = fileName.substring(lastIndex + 1);
        } else {
            LOGGER.warn("Unable to extract extension for file: {}", fileName);
        }

        return fileExtension;
    }

    private boolean isValidExtension(String fileName) {
        String fileExtension = extractExtension(fileName);

        return photoDuplicateFinderConfig.getExtensions().stream()
                .anyMatch(ext -> ext.equalsIgnoreCase(fileExtension));
    }
}
