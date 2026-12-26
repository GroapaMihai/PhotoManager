package org.bitwise.strategy;

import org.bitwise.model.PhotoInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

public interface PhotoInfoStrategy {
    PhotoInfo extractPhotoInfoFromFile(Path filePath, BasicFileAttributes attrs) throws IOException;
}
