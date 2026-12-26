package org.bitwise;

import org.bitwise.organiser.PhotoOrganiser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.IOException;

@SpringBootApplication
public class PhotoManagerOrganiser implements CommandLineRunner {

    @Autowired
    private PhotoOrganiser photoOrganiser;

    public static void main(String[] args) {
        SpringApplication.run(PhotoManagerOrganiser.class, args);
    }

    @Override
    public void run(String... args) throws IOException {
        photoOrganiser.organise();
    }
}