package com.evergreen.bookings.service;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.evergreen.bookings.entity.BusinessDetails;
import com.razorpay.RazorpayException;
import com.razorpay.RazorpayClient;

@Service
public class RazorPayService {
    @Value("${razorpay.key-id}")
    private String KEY_ID;

    @Value("${razorpay.key-secret}")
    private String KEY_SECRET;

    public String createRazorpayAccount(BusinessDetails businessDetails) throws RazorpayException {
        
        JSONObject body = new JSONObject();
        
        body.put("email", businessDetails.getUser().getEmail());
        body.put("phone", businessDetails.getPhone());
        body.put("type", "route");
        body.put("reference_id", businessDetails.getUser().getUsername() + System.currentTimeMillis());
        body.put("legal_business_name", businessDetails.getBusinessname());
        body.put("customer_facing_business_name", businessDetails.getBusinessname());
        body.put("business_type", businessDetails.getBusinessType().toString().toLowerCase());

        JSONObject profileObj = new JSONObject();
        profileObj.put("category", "media_and_entertainment");
        profileObj.put("subcategory", "ticketing");
        JSONObject addressObj = new JSONObject();
        JSONObject registeredObj = new JSONObject();
        registeredObj.put("street1", businessDetails.getStreet1());
        registeredObj.put("street2", businessDetails.getStreet2());
        registeredObj.put("city", businessDetails.getCity());
        registeredObj.put("state", businessDetails.getState());
        registeredObj.put("postal_code", businessDetails.getPostal_code());
        registeredObj.put("country", businessDetails.getCountry());

        addressObj.put("registered", registeredObj);
        profileObj.put("addresses", addressObj);
        body.put("profile", profileObj);

        try {
            var client = new RazorpayClient(KEY_ID, KEY_SECRET);
            var account = client.account.create(body);
            var razorpayId = account.get("id").toString();
            return razorpayId;
        } catch (RazorpayException e) {
            throw new RazorpayException("Failed to create Razorpay account: " + e.getMessage(), e);
        }
    }
}