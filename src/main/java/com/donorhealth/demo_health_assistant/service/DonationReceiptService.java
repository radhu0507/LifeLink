package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.Donation;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class DonationReceiptService {

    private final DonationService donationService;

    private final Path uploadDirectory =
            Paths.get("uploads/donation-receipts");

    public DonationReceiptService(DonationService donationService) {
        this.donationService = donationService;
    }

    public Donation uploadReceipt(Donation donation, MultipartFile file)
            throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a receipt file.");
        }

        String contentType = file.getContentType();

        if (contentType == null ||
                !(contentType.equals("application/pdf")
                        || contentType.equals("image/jpeg")
                        || contentType.equals("image/png"))) {

            throw new IllegalArgumentException(
                    "Only PDF, JPG, and PNG files are allowed.");
        }

        Files.createDirectories(uploadDirectory);

        String originalFilename = file.getOriginalFilename();

        String extension = "";

        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(
                    originalFilename.lastIndexOf("."));
        }

        String filename = UUID.randomUUID() + extension;

        Path filePath = uploadDirectory.resolve(filename);

        Files.copy(file.getInputStream(), filePath);

        return donationService.attachReceipt(
                donation,
                filePath.toString()
        );
    }
}
