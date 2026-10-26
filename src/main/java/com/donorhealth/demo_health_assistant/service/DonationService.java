package com.donorhealth.demo_health_assistant.service;
import org.springframework.transaction.annotation.Transactional;
import com.donorhealth.demo_health_assistant.dto.DonationRequest;
import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.model.DonationStatus;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.DonationRepository;
import org.springframework.stereotype.Service;


import java.util.List;
import java.util.Optional;

@Service
public class DonationService {

    private final DonationRepository donationRepository;

    public DonationService(DonationRepository donationRepository) {
        this.donationRepository = donationRepository;
    }

    @Transactional
    public Donation createDonation(User donor, DonationRequest request) {
        Donation donation = new Donation();
        donation.setDonor(donor);
        donation.setRecipientName(request.getRecipientName());
        donation.setDonationDate(request.getDonationDate());
        donation.setLocation(request.getLocation());
        donation.setStatus(DonationStatus.PENDING);
        return donationRepository.save(donation);
    }

    @Transactional(readOnly = true)
    public List<Donation> getDonorHistory(Long donorId) {
        return donationRepository.findByDonorIdOrderByDonationDateDesc(donorId);
    }

    @Transactional(readOnly = true)
    public List<Donation> getCompletedDonations(Long donorId) {
        return donationRepository.findByDonorIdAndStatusOrderByDonationDateDesc(donorId, DonationStatus.COMPLETED);
    }

    @Transactional(readOnly = true)
    public long countCompletedDonations(Long donorId) {
        return donationRepository.countByDonorIdAndStatus(donorId, DonationStatus.COMPLETED);
    }

    @Transactional(readOnly = true)
    public Optional<Donation> getLatestCompletedDonation(Long donorId) {
        return donationRepository.findFirstByDonorIdAndStatusOrderByDonationDateDesc(donorId, DonationStatus.COMPLETED);
    }
    @Transactional
    public Donation attachReceipt(Donation donation, String receiptFilePath) {
        donation.setReceiptFilePath(receiptFilePath);
        return donationRepository.save(donation);
    }
}
