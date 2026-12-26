package org.bitwise.organiser;

import org.apache.commons.imaging.ImageReadException;
import org.apache.commons.imaging.ImageWriteException;
import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.common.ImageMetadata;
import org.apache.commons.imaging.formats.jpeg.JpegImageMetadata;
import org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter;
import org.apache.commons.imaging.formats.tiff.TiffImageMetadata;
import org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;
import org.bitwise.config.PhotoManagerConfig;
import org.bitwise.model.PhotoInfo;
import org.bitwise.strategy.PhotoInfoStrategy;
import org.bitwise.strategy.impl.PhotoInfoDateTakenStrategy;
import org.bitwise.strategy.impl.PhotoInfoNameStrategy;
import org.bitwise.strategy.impl.VideoInfoDateTakenStrategy;
import org.bitwise.strategy.impl.VideoInfoNameStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.UUID;

@Service
public class PhotoOrganiser {
    private static final Logger LOGGER = LoggerFactory.getLogger(PhotoOrganiser.class);

    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy:MM:dd HH:mm:ss");

    private final PhotoManagerConfig photoManagerConfig;

    private final PhotoInfoDateTakenStrategy dateTakenStrategy;

    private final PhotoInfoNameStrategy nameStrategy;

    private final VideoInfoDateTakenStrategy videoDateTakenStrategy;

    private final VideoInfoNameStrategy videoNameStrategy;

    private final PhotoInfoStrategy[] strategies;

    @Autowired
    public PhotoOrganiser(PhotoManagerConfig photoManagerConfig,
                          PhotoInfoDateTakenStrategy dateTakenStrategy,
                          PhotoInfoNameStrategy nameStrategy,
                          VideoInfoDateTakenStrategy videoDateTakenStrategy,
                          VideoInfoNameStrategy videoNameStrategy) {
        this.photoManagerConfig = photoManagerConfig;
        this.dateTakenStrategy = dateTakenStrategy;
        this.nameStrategy = nameStrategy;
        this.videoDateTakenStrategy = videoDateTakenStrategy;
        this.videoNameStrategy = videoNameStrategy;

        this.strategies = new PhotoInfoStrategy[] {
            this.dateTakenStrategy,
            this.videoDateTakenStrategy,
            this.nameStrategy,
            this.videoNameStrategy
        };
    }

    @PostConstruct
    public void logConfigInfo() {
        LOGGER.info("Configuration: {}", photoManagerConfig);
        LOGGER.info("Strategies: {}", (Object) strategies);
    }

    public void organise() throws IOException {
        Path inputDirectory = Paths.get(photoManagerConfig.getInputPath());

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

        PhotoInfo photoInfo = null;

        for (PhotoInfoStrategy strategy : strategies) {
            photoInfo = strategy.extractPhotoInfoFromFile(filePath, attrs);

            if (photoInfo == null) {
                LOGGER.warn("Could not extract photo info using {}", strategy);
            } else {
                LOGGER.info("Extracted photo info using {}: {}", strategy, photoInfo);
                break;
            }
        }

        if (photoInfo == null) {
            LOGGER.error("No strategy could be used to extract photo info for file {}", filePath.getFileName());
        } else if (dateTakenStrategy.equals(photoInfo.getStrategy())
                || videoDateTakenStrategy.equals(photoInfo.getStrategy())) {
            moveAndRenameMediaFile(photoInfo);
        } else if (nameStrategy.equals(photoInfo.getStrategy())
                || videoNameStrategy.equals(photoInfo.getStrategy())) {
            moveRenameAndSetDateTakenForMediaFile(photoInfo);
        }
    }

    private void moveAndRenameMediaFile(PhotoInfo photoInfo) throws IOException {
        String outputDirectory = buildOutputDirectory(photoInfo);
        String outputFileName = buildOutputFileName(photoInfo);

        moveAndRenameFile(photoInfo.getFilePath(), outputDirectory, outputFileName);

        LOGGER.info("File {} moved to: {}", outputFileName, outputDirectory);
    }

    private void moveRenameAndSetDateTakenForMediaFile(PhotoInfo photoInfo) throws IOException {
        String outputDirectory = buildOutputDirectory(photoInfo);
        String outputFileName = buildOutputFileName(photoInfo);
        String dateTakenString = getStringFromDateTaken(photoInfo.getDateTaken());

        boolean result = copyRenameAndSetDateTakenForMediaFile(photoInfo.getFilePath(), outputDirectory, outputFileName, dateTakenString, photoInfo.getDateTaken());

        // if the date taken was set and file copied then delete the original file
        if (result) {
            Files.delete(Paths.get(photoInfo.getFilePath()));

            LOGGER.info("File {} moved to: {}", outputFileName, outputDirectory);
        }
    }

    private boolean copyRenameAndSetDateTakenForMediaFile(String sourceFilePath,
                                                      String destinationDirectory,
                                                      String newFileName,
                                                      String dateTakenString,
                                                      Date dateTaken) throws IOException {
        File srcImageFile = Paths.get(sourceFilePath).toFile();
        Path destinationPath = Paths.get(destinationDirectory, newFileName);
        File dstImageFile = Paths.get(destinationPath.toString()).toFile();

        // Create the destination directory if it doesn't exist
        Files.createDirectories(destinationPath.getParent());

        if (isJpegFile(srcImageFile.getName()) && writeJpegExifDateTaken(srcImageFile, dstImageFile, dateTakenString)) {
            return true;
        }

        // EXIF rewriting is only supported for JPEG; for other formats (PNG, BMP, GIF, MP4, etc.)
        // fall back to copying the file as-is and stamping the filesystem date taken instead.
        return copyFileAndSetFileSystemDateTaken(srcImageFile.toPath(), destinationPath, dateTaken);
    }

    private boolean isJpegFile(String fileName) {
        String extension = extractExtension(fileName);

        return "jpg".equalsIgnoreCase(extension) || "jpeg".equalsIgnoreCase(extension);
    }

    private boolean writeJpegExifDateTaken(File srcImageFile, File dstImageFile, String dateTakenString) {
        try {
            ImageMetadata metadata = Imaging.getMetadata(srcImageFile);

            if (!(metadata instanceof JpegImageMetadata jpegMetadata)) {
                return false;
            }

            TiffOutputSet outputSet = null;
            TiffImageMetadata exifMetadata = jpegMetadata.getExif();

            if (exifMetadata != null) {
                outputSet = exifMetadata.getOutputSet();
            }

            if (outputSet == null) {
                outputSet = new TiffOutputSet();
            }

            TiffOutputDirectory exifDirectory = outputSet.getOrCreateExifDirectory();

            exifDirectory.removeField(ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL);
            exifDirectory.add(ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL, dateTakenString);

            try (FileOutputStream fos = new FileOutputStream(dstImageFile);
                 OutputStream os = new BufferedOutputStream(fos)) {
                new ExifRewriter().updateExifMetadataLossless(srcImageFile, os, outputSet);
            }

            return true;
        } catch (ImageReadException | ImageWriteException | IOException | IllegalArgumentException e) {
            LOGGER.warn("Could not set EXIF date taken metadata for {}: {}", srcImageFile.getName(), e.getMessage());
        }

        return false;
    }

    private boolean copyFileAndSetFileSystemDateTaken(Path sourcePath, Path destinationPath, Date dateTaken) {
        try {
            Files.copy(sourcePath, destinationPath, StandardCopyOption.REPLACE_EXISTING);

            if (dateTaken != null) {
                FileTime fileTime = FileTime.fromMillis(dateTaken.getTime());
                BasicFileAttributeView attributes = Files.getFileAttributeView(destinationPath, BasicFileAttributeView.class);
                attributes.setTimes(fileTime, fileTime, fileTime);
            }

            LOGGER.info("EXIF not supported for {}, set file system date taken instead", destinationPath.getFileName());

            return true;
        } catch (IOException e) {
            LOGGER.warn("Could not copy file and set date taken metadata: {}", e.getMessage());
        }

        return false;
    }

    private void moveAndRenameFile(String sourceFilePath,
                                   String destinationDirectory,
                                   String newFileName) throws IOException {
        // Create Path objects for source file and destination directory
        Path sourcePath = Paths.get(sourceFilePath);
        Path destinationPath = Paths.get(destinationDirectory, newFileName);

        // Create the destination directory if it doesn't exist
        Files.createDirectories(destinationPath.getParent());

        // Move the file and rename it
        Files.move(sourcePath, destinationPath, StandardCopyOption.REPLACE_EXISTING);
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

    private boolean isVideoStrategy(PhotoInfoStrategy strategy) {
        return videoDateTakenStrategy.equals(strategy) || videoNameStrategy.equals(strategy);
    }

    private boolean isValidExtension(String fileName) {
        String fileExtension = extractExtension(fileName);

        return photoManagerConfig.getExtensions().stream()
                .anyMatch(ext -> ext.equalsIgnoreCase(fileExtension));
    }

    private String buildOutputDirectory(PhotoInfo photoInfo) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(photoInfo.getDateTaken());

        int year = calendar.get(Calendar.YEAR);

        return photoManagerConfig.getOutputPath() + "\\" + year;
    }

    private String buildOutputFileName(PhotoInfo photoInfo) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(photoInfo.getDateTaken());

        int month = 1 + calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);
        int second = calendar.get(Calendar.SECOND);

        StringBuilder sb = new StringBuilder();
        String monthString = month < 10 ? "0" + month : String.valueOf(month);
        String dayString = day < 10 ? "0" + day : String.valueOf(day);
        String hourString = hour == 0 ? null : (hour < 10 ? "0" + hour : String.valueOf(hour));
        String minuteString = minute == 0 ? null : (minute < 10 ? "0" + minute : String.valueOf(minute));
        String secondString = second == 0 ? null : (second < 10 ? "0" + second : String.valueOf(second));
        String fileExtension = extractExtension(photoInfo.getFilePath());

        // Generate a random UUID
        UUID uuid = UUID.randomUUID();
        String uuidString = uuid.toString();

        if (isVideoStrategy(photoInfo.getStrategy())) {
            sb.append("v_");
        }

        sb.append("Month_").append(monthString).append("_Day_")
                .append(dayString).append("_");

        if (hourString != null && minuteString != null && secondString != null) {
            sb.append("Time_")
                .append(hourString).append("_")
                .append(minuteString).append("_")
                .append(secondString).append("_");
        }

        return sb.append(uuidString, 0, uuidString.indexOf("-"))
            .append(".").append(fileExtension)
            .toString();
    }

    private String getStringFromDateTaken(Date dateTaken) {
        if (dateTaken == null) {
            return null;
        }

        return dateFormat.format(dateTaken);
    }
}
