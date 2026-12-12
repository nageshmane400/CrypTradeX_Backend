package com.trading.service;

import com.trading.config.JwtProvider;
import com.trading.domain.VerificationType;
import com.trading.exception.UserException;
import com.trading.modal.TwoFactorAuth;
import com.trading.modal.User;
import com.trading.repository.UserRepository;
import com.trading.request.UpdateProfileRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;


@Service
public class UserServiceImplementation implements UserService {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;
	
	
	@Override
	public User findUserProfileByJwt(String jwt) throws UserException {
		String email= JwtProvider.getEmailFromJwtToken(jwt);
		
		
		User user = userRepository.findByEmail(email);
		
		if(user==null) {
			throw new UserException("user not exist with email "+email);
		}
		return user;
	}
	
	@Override
	public User findUserByEmail(String username) throws UserException {
		
		User user=userRepository.findByEmail(username);
		
		if(user!=null) {
			
			return user;
		}
		
		throw new UserException("user not exist with username "+username);
	}

	@Override
	public User findUserById(Long userId) throws UserException {
		Optional<User> opt = userRepository.findById(userId);
		
		if(opt.isEmpty()) {
			throw new UserException("user not found with id "+userId);
		}
		return opt.get();
	}

	@Override
	public User verifyUser(User user) throws UserException {
		user.setVerified(true);
		return userRepository.save(user);
	}

	@Override
	public User enabledTwoFactorAuthentication(
			VerificationType verificationType, String sendTo, User user) throws UserException {
		TwoFactorAuth twoFactorAuth=new TwoFactorAuth();
		twoFactorAuth.setEnabled(true);
		twoFactorAuth.setSendTo(verificationType);

		user.setTwoFactorAuth(twoFactorAuth);
		return userRepository.save(user);
	}

	@Override
	public User updatePassword(User user, String newPassword) {
		user.setPassword(passwordEncoder.encode(newPassword));
		return userRepository.save(user);
	}

	@Override
	public User changePassword(User user, String currentPassword, String newPassword) throws UserException {
		if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
			throw new UserException("Current password is incorrect");
		}
		if (newPassword == null || newPassword.length() < 8) {
			throw new UserException("New password must be at least 8 characters long");
		}
		user.setPassword(passwordEncoder.encode(newPassword));
		return userRepository.save(user);
	}

	@Override
	public User updateUserProfile(User user, UpdateProfileRequest req) throws UserException {
		if (req == null) {
			throw new UserException("Profile update payload is required");
		}
		if (req.getFullName() != null && !req.getFullName().isBlank()) {
			user.setFullName(req.getFullName().trim());
		}
		if (req.getMobile() != null) {
			user.setMobile(req.getMobile().trim());
		}
		if (req.getDateOfBirth() != null) {
			user.setDateOfBirth(req.getDateOfBirth().trim());
		}
		if (req.getNationality() != null) {
			user.setNationality(req.getNationality().trim());
		}
		if (req.getAddress() != null) {
			user.setAddress(req.getAddress().trim());
		}
		if (req.getCity() != null) {
			user.setCity(req.getCity().trim());
		}
		if (req.getPostcode() != null) {
			user.setPostcode(req.getPostcode().trim());
		}
		if (req.getCountry() != null) {
			user.setCountry(req.getCountry().trim());
		}
		if (req.getPreferredCurrency() != null && !req.getPreferredCurrency().isBlank()) {
			user.setPreferredCurrency(req.getPreferredCurrency().trim().toUpperCase());
		}
		return userRepository.save(user);
	}

	@Override
	public void sendUpdatePasswordOtp(String email, String otp) {

	}

}
