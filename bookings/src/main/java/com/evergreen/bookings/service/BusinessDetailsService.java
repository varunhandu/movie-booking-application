package com.evergreen.bookings.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.evergreen.bookings.entity.BusinessDetails;
import com.evergreen.bookings.DTO.BusinessType;
import com.evergreen.bookings.entity.User;
import com.evergreen.bookings.repository.BusinessDetailsRepo;

@Service
public class BusinessDetailsService {
    @Autowired
    private BusinessDetailsRepo businessDetailsRepo;

    @Autowired
    private RazorPayService razorPayService;

    public List<BusinessDetails> ListAllBusinessDetails() {
        return businessDetailsRepo.findAll();
    }

    public BusinessDetails AddAdminBusinessDetails(String businessName, 
                                                   String phone, 
                                                   BusinessType businessType, 
                                                   String street1,
                                                   String street2,
                                                   String city,    
                                                   String state,
                                                   String postal_code,
                                                   String country,
                                                   String ifscCode,
                                                   String accountNumber,
                                                   User user) throws Exception {
        if (businessDetailsRepo.findByUser(user) != null) {
            throw new Exception("Business details already exist for this user.");
        }
        
        BusinessDetails businessDetails = new BusinessDetails();
        businessDetails.setBusinessname(businessName);
        businessDetails.setPhone(phone);
        businessDetails.setBusinessType(businessType);
        businessDetails.setUser(user);
        businessDetails.setStreet1(street1);
        businessDetails.setStreet2(street2);
        businessDetails.setCity(city);
        businessDetails.setState(state);
        businessDetails.setPostal_code(postal_code);
        businessDetails.setCountry(country);
        businessDetails.setIfscCode(ifscCode);
        businessDetails.setAccountNumber(accountNumber);
        businessDetails.setIsActivated(false); // Default to false until Razorpay account is created

        // CALL RAZORPAY SERVICE TO CREATE razorpayId
        try {
            String razorpayId = razorPayService.createRazorpayAccount(businessDetails);
            businessDetails.setRazorpayId(razorpayId);
            businessDetailsRepo.save(businessDetails);
        } catch (Exception e) {
            throw new Exception("Failed to create Razorpay account: " + e.getMessage());
            
        }
        return businessDetailsRepo.save(businessDetails);
    }

    public String getRazorpayId(User admin) {
        BusinessDetails businessDetails = businessDetailsRepo.findByUser(admin);
        return businessDetails.getRazorpayId();
    }
    
}
