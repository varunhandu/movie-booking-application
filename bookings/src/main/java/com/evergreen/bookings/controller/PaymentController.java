// package com.evergreen.bookings.controller;


// import org.springframework.beans.factory.annotation.Autowired;
// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.web.bind.annotation.PostMapping;
// import org.springframework.web.bind.annotation.RequestMapping;
// import org.springframework.web.bind.annotation.RequestParam;
// import org.springframework.web.bind.annotation.RestController;
// import org.springframework.web.servlet.view.RedirectView;

// import com.evergreen.bookings.service.BookingService;
// import com.razorpay.RazorpayException;
// import com.razorpay.Utils;


// @RestController
// @RequestMapping("/api/booking")
// public class PaymentController {
//     @Autowired
//     private BookingService bookingService;

//     @PostMapping("/payment-callback")
//     public RedirectView paymentCallback(
//             @RequestParam("razorpay_order_id") String razorpayOrderId,
//             @RequestParam("razorpay_payment_id") String razorpayPaymentId,
//             @RequestParam("razorpay_signature") String razorpaySignature,
//             @Value("${razorpay.key-secret}") String KEY_SECRET,
//             @RequestParam("booking_id") String bookingId)
//             throws RazorpayException {
//         try {
//             String signature = razorpayOrderId + "|" + razorpayPaymentId;
//             boolean isValid = Utils.verifySignature(signature, razorpaySignature, KEY_SECRET);

//             if (isValid) {
//                 // TODO: MENTION THE REDIRECT URL FOR SUCCESS
//                 /*
//                   TODO:  we will mark the seats as booked in the database
//                   but this should be done in from the webhook file which needs to be created
//                  */
//                 bookingService.confirmBooking(bookingId, razorpayPaymentId);
//                 RedirectView redirectView = new RedirectView("/url/to/success" + razorpayOrderId);
//                 return redirectView;
//             } else {
//                 // TODO: MENTION THE REDIRECT URL FOR FAILURE
//                 bookingService.cancelBooking(bookingId);
//                 return new RedirectView("/failure.html"); 
//             }
//         } catch (RazorpayException e) {
//             System.err.println("Razorpay Exception during callback: " + e.getMessage());
//             throw e;
//         } catch (Exception e) {
//             System.err.println("General Exception during callback: " + e.getMessage());
//             throw new RazorpayException("General exception during callback");
//         }
//     }
// }