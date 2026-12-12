package com.trading.controller;

import com.trading.domain.USER_ROLE;
import com.trading.domain.VerificationType;
import com.trading.exception.UserException;
import com.trading.modal.ForgotPasswordToken;
import com.trading.modal.User;
import com.trading.modal.VerificationCode;
import com.trading.request.ResetPasswordRequest;
import com.trading.request.UpdatePasswordRequest;
import com.trading.request.UpdateProfileRequest;
import com.trading.response.ApiResponse;
import com.trading.response.AuthResponse;
import com.trading.service.EmailService;
import com.trading.service.ForgotPasswordService;
import com.trading.service.UserService;
import com.trading.service.VerificationService;
import com.trading.utils.OtpUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;


@RestController
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private VerificationService verificationService;

    @Autowired
    private ForgotPasswordService forgotPasswordService;

    @Autowired
    private EmailService emailService;


    @GetMapping("/api/users/profile")
    public ResponseEntity<User> getUserProfileHandler(
            @RequestHeader("Authorization") String jwt) throws UserException {

        User user = userService.findUserProfileByJwt(jwt);
        user.setPassword(null);

        return new ResponseEntity<>(user, HttpStatus.ACCEPTED);
    }

    @PatchMapping("/api/users/profile")
    public ResponseEntity<User> updateUserProfileHandler(
            @RequestHeader("Authorization") String jwt,
            @RequestBody UpdateProfileRequest req) throws UserException {

        User user = userService.findUserProfileByJwt(jwt);
        User updatedUser = userService.updateUserProfile(user, req);
        updatedUser.setPassword(null);

        return ResponseEntity.ok(updatedUser);
    }

    @GetMapping("/api/users/{userId}")
    public ResponseEntity<User> findUserById(
            @PathVariable Long userId,
            @RequestHeader("Authorization") String jwt) throws UserException {

        User caller = userService.findUserProfileByJwt(jwt);
        if (!caller.getId().equals(userId) && caller.getRole() != USER_ROLE.ROLE_ADMIN) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        User user = userService.findUserById(userId);
        user.setPassword(null);

        return new ResponseEntity<>(user, HttpStatus.ACCEPTED);
    }

    @GetMapping("/api/users/email/{email}")
    public ResponseEntity<User> findUserByEmail(
            @PathVariable String email,
            @RequestHeader("Authorization") String jwt) throws UserException {

        User caller = userService.findUserProfileByJwt(jwt);
        if (!caller.getEmail().equalsIgnoreCase(email) && caller.getRole() != USER_ROLE.ROLE_ADMIN) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        User user = userService.findUserByEmail(email);
        user.setPassword(null);

        return new ResponseEntity<>(user, HttpStatus.ACCEPTED);
    }

    @PatchMapping("/api/users/enable-two-factor/verify-otp/{otp}")
    public ResponseEntity<User> enabledTwoFactorAuthentication(
            @RequestHeader("Authorization") String jwt,
            @PathVariable String otp
    ) throws Exception {


        User user = userService.findUserProfileByJwt(jwt);


        VerificationCode verificationCode = verificationService.findUsersVerification(user);

        String sendTo=verificationCode.getVerificationType().equals(VerificationType.EMAIL)?verificationCode.getEmail():verificationCode.getMobile();


        boolean isVerified = verificationService.VerifyOtp(otp, verificationCode);

        if (isVerified) {
            User updatedUser = userService.enabledTwoFactorAuthentication(verificationCode.getVerificationType(),
                    sendTo,user);
            verificationService.deleteVerification(verificationCode);
            return ResponseEntity.ok(updatedUser);
        }
        throw new Exception("wrong otp");

    }



    @PatchMapping("/api/users/change-password")
    public ResponseEntity<ApiResponse> changePassword(
            @RequestHeader("Authorization") String jwt,
            @RequestBody Map<String, String> req
    ) throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        userService.changePassword(user, req.get("currentPassword"), req.get("newPassword"));
        return ResponseEntity.ok(new ApiResponse("Password updated successfully", true));
    }

    @PatchMapping("/auth/users/reset-password/verify-otp")
    public ResponseEntity<ApiResponse> resetPassword(
            @RequestParam String id,
            @RequestBody ResetPasswordRequest req
    ) throws Exception {
        ForgotPasswordToken forgotPasswordToken=forgotPasswordService.findById(id);
        if (forgotPasswordToken == null) {
            throw new Exception("invalid or expired reset token");
        }

        boolean isVerified = forgotPasswordService.verifyToken(forgotPasswordToken,req.getOtp());

        if (isVerified) {

            userService.updatePassword(forgotPasswordToken.getUser(),req.getPassword());
            forgotPasswordService.deleteToken(forgotPasswordToken);
            ApiResponse apiResponse=new ApiResponse();
            apiResponse.setMessage("password updated successfully");
            return ResponseEntity.ok(apiResponse);
        }
        throw new Exception("wrong otp");

    }

    @PostMapping("/auth/users/reset-password/send-otp")
    public ResponseEntity<AuthResponse> sendUpdatePasswordOTP(
            @RequestBody UpdatePasswordRequest req)
            throws Exception {

        User user = userService.findUserByEmail(req.getSendTo());
        String otp= OtpUtils.generateOTP();
        UUID uuid = UUID.randomUUID();
        String id = uuid.toString();

        ForgotPasswordToken existingToken = forgotPasswordService.findByUser(user.getId());
        if (existingToken != null) {
            forgotPasswordService.deleteToken(existingToken);
        }

        ForgotPasswordToken token = forgotPasswordService.createToken(
                user, id, otp, req.getVerificationType(), req.getSendTo()
        );

        if(req.getVerificationType().equals(VerificationType.EMAIL)){
            emailService.sendVerificationOtpEmail(
                    user.getEmail(),
                    token.getOtp()
            );
        }

        AuthResponse res=new AuthResponse();
        res.setSession(token.getId());
        res.setMessage("Password Reset OTP sent successfully.");

        return ResponseEntity.ok(res);

    }

    @PatchMapping("/api/users/verification/verify-otp/{otp}")
    public ResponseEntity<User> verifyOTP(
            @RequestHeader("Authorization") String jwt,
            @PathVariable String otp
    ) throws Exception {


        User user = userService.findUserProfileByJwt(jwt);


        VerificationCode verificationCode = verificationService.findUsersVerification(user);


        boolean isVerified = verificationService.VerifyOtp(otp, verificationCode);

        if (isVerified) {
            verificationService.deleteVerification(verificationCode);
            User verifiedUser = userService.verifyUser(user);
            return ResponseEntity.ok(verifiedUser);
        }
        throw new Exception("wrong otp");

    }

    @PostMapping("/api/users/verification/{verificationType}/send-otp")
    public ResponseEntity<String> sendVerificationOTP(
            @PathVariable VerificationType verificationType,
            @RequestHeader("Authorization") String jwt)
            throws Exception {

        User user = userService.findUserProfileByJwt(jwt);

        VerificationCode existingVerification = verificationService.findUsersVerification(user);
        if (existingVerification != null) {
            verificationService.deleteVerification(existingVerification);
        }

        VerificationCode verificationCode = verificationService.sendVerificationOTP(user, verificationType);


        if(verificationType.equals(VerificationType.EMAIL)){
            emailService.sendVerificationOtpEmail(user.getEmail(), verificationCode.getOtp());
        }



        return ResponseEntity.ok("Verification OTP sent successfully.");

    }

}