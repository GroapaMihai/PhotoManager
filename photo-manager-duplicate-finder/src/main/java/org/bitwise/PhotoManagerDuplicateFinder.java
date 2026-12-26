package org.bitwise;

import org.bitwise.duplicate.PhotoDuplicateFinder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.IOException;

@SpringBootApplication
public class PhotoManagerDuplicateFinder implements CommandLineRunner {

    @Autowired
    private PhotoDuplicateFinder photoDuplicateFinder;

    public static void main(String[] args) {
        SpringApplication.run(PhotoManagerDuplicateFinder.class, args);
    }

    @Override
    public void run(String... args) throws IOException {
        photoDuplicateFinder.findDuplicates();
        photoDuplicateFinder.printDuplicates();
    }
}