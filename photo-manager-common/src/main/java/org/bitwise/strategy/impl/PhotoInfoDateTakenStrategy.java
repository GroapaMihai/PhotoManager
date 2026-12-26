package org.bitwise.strategy.impl;

import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.common.ImageMetadata;
import org.apache.commons.imaging.formats.jpeg.JpegImageMetadata;
import org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants;
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants;
import org.bitwise.model.PhotoInfo;
import org.bitwise.strategy.PhotoInfoStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

@Service
public class PhotoInfoDateTakenStrategy implements PhotoInfoStrategy {
    private static final Logger LOGGER = LoggerFactory.getLogger(PhotoInfoDateTakenStrategy.class);

    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy:MM:dd HH:mm:ss");

    @Override
    public PhotoInfo extractPhotoInfoFromFile(Path filePath, BasicFileAttributes attrs) {
        File imageFile = filePath.toFile();
        double fileSizeInMB = (double) attrs.size() / (1024 * 1024);

        try {
            ImageMetadata metadata = Imaging.getMetadata(imageFile);

            if (metadata instanceof JpegImageMetadata) {
                JpegImageMetadata jpegMetadata = (JpegImageMetadata) metadata;
                String[] makeArray = jpegMetadata.getExif().getFieldValue(TiffTagConstants.TIFF_TAG_MAKE);
                String[] modelArray = jpegMetadata.getExif().getFieldValue(TiffTagConstants.TIFF_TAG_MODEL);
                String[] dateTakenArray = jpegMetadata.getExif().getFieldValue(ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL);
                Date dateTaken = getDateTakenFromString(dateTakenArray != null && dateTakenArray.length > 0 ? dateTakenArray[0] : null);

                // Fall back to another strategy (e.g. file name) if no date taken could be extracted
                if (dateTaken == null) {
                    return null;
                }

                return PhotoInfo.builder()
                        .filePath(filePath.toString())
                        .deviceMake(makeArray != null && makeArray.length > 0 ? makeArray[0] : null)
                        .deviceModel(modelArray != null && modelArray.length > 0 ? modelArray[0] : null)
                        .size(fileSizeInMB)
                        .dateTaken(dateTaken)
                        .strategy(this)
                        .build();
            }
        } catch (Exception e) {
            return null;
        }

        return null;
    }

    private Date getDateTakenFromString(String dateTakenString) {
        if (dateTakenString == null) {
            return null;
        }

        try {
            return dateFormat.parse(dateTakenString);
        } catch (ParseException e) {
            LOGGER.warn("Could not parse date taken for string: {}", dateTakenString);
        }

        return null;
    }

    @Override
    public String toString() {
        return this.getClass().getSimpleName();
    }
}
