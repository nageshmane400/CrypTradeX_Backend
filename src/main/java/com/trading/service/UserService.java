package com.trading.service;

import com.trading.domain.VerificationType;
import com.trading.exception.UserException;
import com.trading.modal.User;
import com.trading.request.UpdateProfileRequest;

public interface UserService {

	public User findUserProfileByJwt(String jwt) throws UserException;
	
	public User findUserByEmail(String email) throws UserException;
	
	public User findUserById(Long userId) throws UserException;

	public User verifyUser(User user) throws UserException;

	public User enabledTwoFactorAuthentication(VerificationType verificationType,
											   String sendTo, User user) throws UserException;

//	public List<User> getPenddingRestaurantOwner();

	User updatePassword(User user, String newPassword);

	User changePassword(User user, String currentPassword, String newPassword) throws UserException;

	User updateUserProfile(User user, UpdateProfileRequest req) throws UserException;

	void sendUpdatePasswordOtp(String email,String otp);

//	void sendPasswordResetEmail(User user);
}
