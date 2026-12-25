package com.pms.system.email.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class EmailServices {

	// this is used for the logging the error
	private static final Logger logger = LoggerFactory.getLogger(EmailServices.class);

	//email base url
	//@Value("${app.system.url}")
	
	@Value("${app.system.url}")
	private String systemUrl;

	@Value("${app.mail.from:system_notification@bnb.bt}")
	private String senderAddress;

	@Value("${spring.mail.username:}")
	private String smtpUsername;

	@Value("${spring.mail.password:}")
	private String smtpPassword;
	
	//spring.mail.username
	
	// import repository
	private final JavaMailSender _mailSender;

	//constructor
	public EmailServices(JavaMailSender mailSender) {
		this._mailSender = mailSender;
	}

	@jakarta.annotation.PostConstruct
	void validateSmtpConfiguration() {
		if (!StringUtils.hasText(smtpUsername) || !StringUtils.hasText(smtpPassword)) {
			logger.error("Amazon SES SMTP credentials are not configured. Set SES_SMTP_USERNAME and SES_SMTP_PASSWORD.");
		} else {
			logger.info("Amazon SES SMTP credentials are configured for sender {}", senderAddress);
		}
	}

	private void sendEmail(SimpleMailMessage message) {
		message.setFrom(senderAddress);
		_mailSender.send(message);
	}

	// email service to send notification to applicant if application is rejected
	public void sendRejectionEmail(String toEmail, String applicantName, Long appId, String remarks) {

		logger.info("@@@Calling the sendRejectionEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();

		message.setTo(toEmail);
		message.setSubject("SPRMS - Application Rejected");

		message.setText("Dear " + applicantName + ",\n\n" + "Your scholarship application (ID: " + appId
				+ ") has been REJECTED.\n\n" + "Remarks: " + remarks + "\n\n" + "Please, submit new Application.\n\n"
				+ "Regards,\nSPRMS Team");

		_mailSender.send(message);
	}

	// email service to send notification to applicant if application is rejected
	public void sendApprovalEmail(String toEmail, String applicantName, Long appId, String remarks) {

		logger.info("@@@Calling the sendRejectionEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();
	

		message.setTo(toEmail);
		message.setSubject("SPRMS - Application Approved");

		message.setText("Dear " + applicantName + ",\n\n" + "Your scholarship application (ID: " + appId
				+ ") has been ACCEPTED.\n\n" + "Remarks: " + remarks + "\n\n"
				+ "This is to confirm you that your application is verified accepted.\n\n" + "Regards,\nSPRMS Team");

		_mailSender.send(message);
		
		JavaMailSenderImpl sender = (JavaMailSenderImpl) _mailSender;
		logger.info("Configured Username: {}", sender.getUsername());
	}

	// email service to send notification to student if course extension is rejected
	public void sendCourseExtensionRejectionEmail(String toEmail, String studentName, String requestId,
			String rejectionReason) {

		logger.info("@@@Calling sendCourseExtensionRejectionEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();

		message.setTo(toEmail);
		message.setSubject("SPRMS - Course Extension Request Rejected");

		message.setText("Dear " + studentName + ",\n\n" + "Your course extension request (Request ID: " + requestId
				+ ") has been REJECTED.\n\n" + "Rejection Reason: " + rejectionReason + "\n\n"
				+ "Please contact the administration for further details or submit a new request if needed.\n\n"
				+ "Regards,\nSPRMS Team");

		_mailSender.send(message);
	}

	public void sendCollegeProgressApprovalEmail(String toEmail, String studentName, String reportId, String remarks) {
		logger.info("@@@Calling sendCollegeProgressApprovalEmail proc...............");

		if (toEmail == null || toEmail.isBlank()) {
			logger.warn("Cannot send college progress approval email because recipient email is empty");
			return;
		}

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("SPRMS - College Progress Report Approved");

		StringBuilder body = new StringBuilder();
		body.append("Dear ").append(studentName != null && !studentName.isBlank() ? studentName : "Student")
				.append(",\n\n");
		body.append("Your college progress report (Report ID: ").append(reportId)
				.append(") has been APPROVED.\n\n");
		if (remarks != null && !remarks.trim().isEmpty()) {
			body.append("Remarks from approver: ").append(remarks).append("\n\n");
		}
		body.append("Please log in to the system for more details.\n\n");
		body.append("Regards,\nSPRMS Team");

		message.setText(body.toString());
		_mailSender.send(message);
	}

	// OTP service for BSA membership verification
	public void sendOTPEmail(String toEmail, String otp) {
		logger.info("@@@Calling sendOTPEmail proc...............");

		if (toEmail == null || toEmail.isBlank()) {
			logger.warn("Cannot send OTP email because recipient email is empty");
			return;
		}

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("SPRMS - BSA Membership Verification OTP");

		String emailBody = "Dear Student,\n\n" +
				"Your One-Time Password (OTP) for BSA membership verification is: " + otp + "\n\n" +
				"This OTP will expire in 10 minutes. Please do not share this OTP with anyone.\n\n" +
				"If you did not request this OTP, please ignore this email.\n\n" +
				"Regards,\nSPRMS Team";

		message.setText(emailBody);
		_mailSender.send(message);

		logger.info("OTP email sent successfully to: {}", toEmail);
	}

	public void sendCollegeProgressNeedsRevisionEmail(String toEmail, String studentName, String reportId, String remarks) {
		logger.info("@@@Calling sendCollegeProgressNeedsRevisionEmail proc...............");

		if (toEmail == null || toEmail.isBlank()) {
			logger.warn("Cannot send college progress revision email because recipient email is empty");
			return;
		}

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("SPRMS - College Progress Report Requires Revision");

		StringBuilder body = new StringBuilder();
		body.append("Dear ").append(studentName != null && !studentName.isBlank() ? studentName : "Student")
				.append(",\n\n");
		body.append("Your college progress report (Report ID: ").append(reportId)
				.append(") requires revision.\n\n");
		if (remarks != null && !remarks.trim().isEmpty()) {
			body.append("Revision remarks: ").append(remarks).append("\n\n");
		}
		body.append("Please review the remarks and submit the corrected report again.\n\n");
		body.append("Regards,\nSPRMS Team");

		message.setText(body.toString());
		_mailSender.send(message);
	}

	// email service to send notification to student if course extension is approved
	public void sendCourseExtensionApprovalEmail(String toEmail, String studentName, String requestId,
			LocalDateTime newDeadline, String remark, String fundingDecision) {

		logger.info("@@@Calling sendCourseExtensionApprovalEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();

		message.setTo(toEmail);
		message.setSubject("SPRMS - Course Extension Request Approved");

		DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMMM yyyy, hh:mm a");
		String formattedDeadline = newDeadline.format(formatter);

		String emailBody = "Dear " + studentName + ",\n\n" + "Your course extension request (Request ID: " + requestId
				+ ") has been APPROVED.\n\n" + "Approval Status: "
				+ (fundingDecision != null && !fundingDecision.trim().isEmpty() ? fundingDecision : "without fund")
				+ "\n\n" + "New Course Deadline: " + formattedDeadline + "\n\n";

		if (remark != null && !remark.trim().isEmpty()) {
			emailBody += remark + "\n\n";
		}

		emailBody += "Regards,\nSPRMS Team";

		message.setText(emailBody);

		_mailSender.send(message);
	}

	// Email notification for reimbursement claim rejection by Focal Officer
	public void sendReimbursementRejectionEmail(String toEmail, String studentName, String claimNumber, 
			String rejectedBy, String remarks) {
		
		logger.info("@@@Calling sendReimbursementRejectionEmail proc...............");
		
		SimpleMailMessage message = new SimpleMailMessage();
		
		message.setTo(toEmail);
		message.setSubject("SPRMS - Reimbursement Claim Rejected");
		
		message.setText("Dear " + studentName + ",\n\n" +
				"Your reimbursement claim (Claim Number: " + claimNumber + ") has been REJECTED by " + rejectedBy + ".\n\n" +
				"Remarks: " + remarks + "\n\n" +
				"You may submit a new reimbursement claim with the required corrections.\n\n" +
				"Regards,\nSPRMS Team");
		
		_mailSender.send(message);
	}

	// Email notification for reimbursement claim rejection by Chief
	public void sendReimbursementChiefRejectionEmail(String toEmail, String studentName, String claimNumber, 
			String remarks) {
		
		logger.info("@@@Calling sendReimbursementChiefRejectionEmail proc...............");
		
		SimpleMailMessage message = new SimpleMailMessage();
		
		message.setTo(toEmail);
		message.setSubject("SPRMS - Reimbursement Claim Rejected by Chief");
		
		message.setText("Dear " + studentName + ",\n\n" +
				"Your reimbursement claim (Claim Number: " + claimNumber + ") has been REJECTED by the Chief.\n\n" +
				"Remarks: " + remarks + "\n\n" +
				"You may submit a new reimbursement claim with the required corrections.\n\n" +
				"Regards,\nSPRMS Team");
		
		_mailSender.send(message);
	}

	// Email notification for reimbursement claim rejection by Finance Officer
	public void sendReimbursementFinanceRejectionEmail(String toEmail, String studentName, String claimNumber, 
			String remarks) {
		
		logger.info("@@@Calling sendReimbursementFinanceRejectionEmail proc...............");
		
		SimpleMailMessage message = new SimpleMailMessage();
		
		message.setTo(toEmail);
		message.setSubject("SPRMS - Reimbursement Claim Rejected by Finance Officer");
		
		message.setText("Dear " + studentName + ",\n\n" +
				"Your reimbursement claim (Claim Number: " + claimNumber + ") has been REJECTED by the Finance Officer.\n\n" +
				"Remarks: " + remarks + "\n\n" +
				"You may submit a new reimbursement claim with the required corrections.\n\n" +
				"Regards,\nSPRMS Team");
		
		_mailSender.send(message);
	}

	// Email notification for reimbursement claim approval/payment
	public void sendReimbursementPaymentEmail(String toEmail, String studentName, String claimNumber, 
			String transactionReference, String paymentAmount) {
		
		logger.info("@@@Calling sendReimbursementPaymentEmail proc...............");
		
		SimpleMailMessage message = new SimpleMailMessage();
		
		message.setTo(toEmail);
		message.setSubject("SPRMS - Reimbursement Claim Payment Processed");
		
		message.setText("Dear " + studentName + ",\n\n" +
				"Your reimbursement claim (Claim Number: " + claimNumber + ") has been PAID.\n\n" +
				"Payment Amount: " + paymentAmount + "\n" +
				"Transaction Reference: " + transactionReference + "\n\n" +
				"The payment has been processed successfully. Please allow 3-5 business days for the amount to reflect in your account.\n\n" +
				"Regards,\nSPRMS Team");
		
		_mailSender.send(message);
	}
    
	// email service to send course extension approval email with PDF attachment
	public void sendCourseExtensionApprovalEmailWithAttachment(String toEmail, String studentName, String requestId,
															   java.time.LocalDateTime newDeadline, String remark, String fundingDecision,
															   byte[] pdfContent, String pdfFileName) {
		logger.info("@@@Calling sendCourseExtensionApprovalEmailWithAttachment proc...............");
		try {
			MimeMessage message = _mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

			helper.setTo(toEmail);
			helper.setSubject("SPRMS - Course Extension Request Approved");

			java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("dd MMMM yyyy, hh:mm a");
			String formattedDeadline = newDeadline != null ? newDeadline.format(formatter) : "N/A";

			StringBuilder emailBody = new StringBuilder();
			emailBody.append("Dear ").append(studentName).append(",\n\n");
			emailBody.append("Your course extension request (Request ID: ").append(requestId).append(") has been APPROVED.\n\n");
			emailBody.append("Funding Decision: ").append(fundingDecision != null ? fundingDecision : "without fund").append("\n\n");
			emailBody.append("New Course End Date: ").append(formattedDeadline).append("\n\n");
			if (remark != null && !remark.trim().isEmpty()) {
				emailBody.append(remark).append("\n\n");
			}
			emailBody.append("Please find the attached approval letter (PDF) for your records.\n\n");
			emailBody.append("Regards,\nSPRMS Team");

			helper.setText(emailBody.toString());

			helper.addAttachment(pdfFileName, new org.springframework.core.io.ByteArrayResource(pdfContent));

			_mailSender.send(message);
			logger.info("Course extension approval email with attachment sent to student: {}", toEmail);
		} catch (MessagingException e) {
			logger.error("Error sending course extension approval email with attachment to {}: {}", toEmail, e.getMessage(), e);
			throw new RuntimeException("Failed to send email with attachment", e);
		}
	}

	// email service to send submission confirmation to the student for course extension
	public void sendCourseExtensionSubmissionConfirmationEmail(String toEmail, String studentName, String requestId) {
		logger.info("@@@Calling sendCourseExtensionSubmissionConfirmationEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("SPRMS - Course Extension Request Submitted");

		String emailBody = "Dear " + studentName + ",\n\n"
				+ "Your course extension request has been submitted to the Focal Officer for review.\n\n"
				+ "Request ID: " + requestId + "\n\n"
				+ "You will be notified once the Focal Officer has reviewed your request.\n\n"
				+ "Regards,\nSPRMS Team";

		message.setText(emailBody);
		_mailSender.send(message);
	}

	// email service to send submission notification to focal officer for course extension
	public void sendCourseExtensionSubmissionToFocalOfficer(String toEmail, String focalOfficerName,
			String studentName, String requestId, String courseName, String courseCode, String remark) {
		logger.info("@@@Calling sendCourseExtensionSubmissionToFocalOfficer proc...............");

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("SPRMS - New Course Extension Request Submitted");

		StringBuilder emailBody = new StringBuilder();
		emailBody.append("Dear ").append(focalOfficerName).append(",\n\n")
			.append("A new course extension request has been submitted and requires your review.\n\n")
			.append("Request Details:\n")
			.append("- Request ID: ").append(requestId).append("\n")
			.append("- Student Name: ").append(studentName).append("\n")
			.append("- Course Name: ").append(courseName).append("\n")
			.append("- Course Code: ").append(courseCode != null ? courseCode : "N/A").append("\n")
			.append("- Remark: ").append(remark != null ? remark : "N/A").append("\n\n")
			.append("Action Required: Please log in to the system to review and process this request.\n\n")
			.append("Regards,\nSPRMS Team");

		message.setText(emailBody.toString());
		_mailSender.send(message);
		logger.info("Course extension submission email sent to focal officer: {}", toEmail);
	}

	// email service to send submission confirmation to the student for scholarship withdrawal
	public void sendScholarshipWithdrawalSubmissionConfirmationToStudent(String toEmail, String studentName, String requestId) {
		logger.info("@@@Calling sendScholarshipWithdrawalSubmissionConfirmationToStudent proc...............");

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("SPRMS - Scholarship Withdrawal Request Submitted");

		String emailBody = "Dear " + studentName + ",\n\n"
				+ "Your scholarship withdrawal request has been submitted to the Focal Officer for review.\n\n"
				+ "Request ID: " + requestId + "\n\n"
				+ "You will be notified once the Focal Officer has reviewed your request.\n\n"
				+ "Regards,\nSPRMS Team";

		message.setText(emailBody);
		_mailSender.send(message);
	}

	// email service to send notification to student if scholarship withdrawal is
	// approved
	public void sendScholarshipWithdrawalApprovalEmail(String toEmail, String studentName, String requestId,
			String approvalRemark) {

		logger.info("@@@Calling sendScholarshipWithdrawalApprovalEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();

		message.setTo(toEmail);
		message.setSubject("SPRMS - Scholarship Withdrawal Request Approved");

		StringBuilder body = new StringBuilder();
		body.append("Dear ").append(studentName).append(",\n\n");
		body.append("Your scholarship withdrawal request (Request ID: ").append(requestId)
				.append(") has been APPROVED.\n\n");
		if (approvalRemark != null && !approvalRemark.trim().isEmpty()) {
			body.append("Remarks from approver: ").append(approvalRemark).append("\n\n");
		}
		body.append("Your scholarship withdrawal has been processed successfully.\n\n");
		body.append("Regards,\nSPRMS Team");

		message.setText(body.toString());

		_mailSender.send(message);
	}

	// email service to send notification to student when scholarship withdrawal legal case is resolved
	public void sendScholarshipWithdrawalLegalCaseResolvedEmail(String toEmail, String studentName, String legalReferenceNo,
			String requestId) {

		logger.info("@@@Calling sendScholarshipWithdrawalLegalCaseResolvedEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("SPRMS - Scholarship Withdrawal Legal Case Resolved");

		StringBuilder body = new StringBuilder();
		body.append("Dear ").append(studentName).append(",\n\n");
		body.append("Your scholarship withdrawal legal case has been resolved.\n\n");
		body.append("Legal Reference No: ").append(legalReferenceNo != null && !legalReferenceNo.trim().isEmpty() ? legalReferenceNo : "Not available").append("\n");
		body.append("Request ID: ").append(requestId).append("\n\n");
		body.append("The scholarship withdrawal request has been resolved successfully.\n\n");
		body.append("Regards,\nSPRMS Team");

		message.setText(body.toString());
		_mailSender.send(message);
		logger.info("Scholarship withdrawal legal case resolved email sent to student: {}", toEmail);
	}

	// email service to send notification to student if scholarship withdrawal is
	// rejected
	public void sendScholarshipWithdrawalRejectionEmail(String toEmail, String studentName, String requestId,
			String rejectionReason) {

		logger.info("@@@Calling sendScholarshipWithdrawalRejectionEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();

		message.setTo(toEmail);
		message.setSubject("SPRMS - Scholarship Withdrawal Request Rejected");

		message.setText("Dear " + studentName + ",\n\n" + "Your scholarship withdrawal request (Request ID: "
				+ requestId + ") has been REJECTED.\n\n" + "Rejection Reason: " + rejectionReason + "\n\n"
				+ "Please contact the administration for further details or submit a new request if needed.\n\n"
				+ "Regards,\nSPRMS Team");

		_mailSender.send(message);
	}

	// testing the mail
	public void sendTestEmail(String to) {

		logger.info("@@@Calling sendTestEmail pro.............");
		SimpleMailMessage message = new SimpleMailMessage();

		message.setTo(to);
		message.setSubject("SPRMS Test Email");
		message.setText("Hello! Email system is working in SPRMS 👍");

		sendEmail(message);
	}

	// email service to send submission notification to focal officer for
	// scholarship withdrawal
	public void sendScholarshipWithdrawalSubmissionToFocalOfficer(String toEmail, String focalOfficerName,
			String studentName, String requestId, String scholarshipName, String withdrawalReason) {

		logger.info("@@@Calling sendScholarshipWithdrawalSubmissionToFocalOfficer proc...............");

		SimpleMailMessage message = new SimpleMailMessage();

		message.setTo(toEmail);
		message.setSubject("SPRMS - New Scholarship Withdrawal Request Submitted");

		String emailBody = "Dear " + focalOfficerName + ",\n\n"
				+ "A new scholarship withdrawal request has been submitted and requires your review.\n\n"
				+ "Request Details:\n" + "- Request ID: " + requestId + "\n" + "- Student Name: " + studentName + "\n"
				+ "- Scholarship Name: " + scholarshipName + "\n" + "- Withdrawal Reason: " + withdrawalReason + "\n\n"
				+ "Action Required: Please log in to the system to review and process this scholarship withdrawal request.\n\n"
				+ "Please login to the system for more details.\n\n" + "Regards,\nSPRMS Team";

		message.setText(emailBody);

		_mailSender.send(message);
		logger.info("Scholarship withdrawal submission email sent to focal officer: {}", toEmail);
	}

	// email service to send notification to student when refund letter is generated
	public void sendScholarshipWithdrawalRefundLetterEmail(String toEmail, String studentName, String requestId,
			String refundAmount, String currency) {

		logger.info("@@@Calling sendScholarshipWithdrawalRefundLetterEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();

		message.setTo(toEmail);
		message.setSubject("SPRMS - Scholarship Refund Letter Generated");

		String emailBody = "Dear " + studentName + ",\n\n" + "Your Scholarship Refund Letter has been generated.\n\n"
				+ "Request ID: " + requestId + "\n\n" + "Refund Amount: " + refundAmount + " " + currency + "\n\n"
				+ "Please find the attached Refund Letter and complete the refund process within the specified period.\n\n"
				+ "For any clarification, please contact the Scholarship Services Division.\n\n" + "Regards,\n\n"
				+ "Scholarship Focal Officer\n\n" + "SPRMS";

		message.setText(emailBody);

		_mailSender.send(message);
		logger.info("Scholarship withdrawal refund letter email sent to student: {}", toEmail);
	}

	// email service to send refund letter with PDF attachment
	    public void sendScholarshipWithdrawalRefundLetterEmailWithAttachment(String toEmail, String studentName,
		    String requestId, String refundAmount, String currency, byte[] pdfContent, String pdfFileName,
		    byte[] supportingContent, String supportingFileName) {

		logger.info("@@@Calling sendScholarshipWithdrawalRefundLetterEmailWithAttachment proc...............");

		try {
			MimeMessage message = _mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

			helper.setTo(toEmail);
			helper.setSubject("SPRMS - Scholarship Refund Letter Generated");

			String emailBody = "Dear " + studentName + ",\n\n"
					+ "Your Scholarship Refund Letter has been generated.\n\n" + "Request ID: " + requestId + "\n\n"
					+ "Refund Amount: " + refundAmount + " " + currency + "\n\n"
					+ "Please find the attached Refund Letter and complete the refund process within the specified period.\n\n"
					+ "For any clarification, please contact the Scholarship Services Division.\n\n" + "Regards,\n\n"
					+ "Scholarship Focal Officer\n\n" + "SPRMS";

			helper.setText(emailBody);

			// Add PDF attachment
			helper.addAttachment(pdfFileName, new ByteArrayResource(pdfContent));

			// Optionally attach supporting document (e.g., adjustment supporting doc)
			if (supportingContent != null && supportingFileName != null && !supportingFileName.isBlank()) {
				try {
					helper.addAttachment(supportingFileName, new ByteArrayResource(supportingContent));
				} catch (Exception ex) {
					logger.warn("Failed to attach supporting document {} to email for {}: {}", supportingFileName, toEmail, ex.getMessage());
				}
			}

			_mailSender.send(message);
			logger.info("Scholarship withdrawal refund letter email with attachment sent to student: {}", toEmail);

		} catch (MessagingException e) {
			logger.error("Error sending refund letter email with attachment to {}: {}", toEmail, e.getMessage(), e);
			throw new RuntimeException("Failed to send email with attachment", e);
		}
	}

	// email service to notify the student that a legal case has been forwarded
	public void sendLegalCaseForwardedEmail(String toEmail, String studentName, String requestId,
			String legalReferenceNo, String caseType, String caseDescription, String remarks) {

		logger.info("@@@Calling sendLegalCaseForwardedEmail proc...............");

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("SPRMS - Legal Case Forwarded");

		StringBuilder body = new StringBuilder();
		body.append("Dear ").append(studentName).append(",\n\n");
		body.append("A legal case has been forwarded for your scholarship withdrawal request.\n\n");
		body.append("Request ID: ").append(requestId).append("\n");
		body.append("Legal Reference No: ").append(legalReferenceNo != null && !legalReferenceNo.trim().isEmpty() ? legalReferenceNo : "Not available").append("\n");
		body.append("Case Type: ").append(caseType).append("\n");
		body.append("Case Description: ").append(caseDescription).append("\n");
		body.append("Remarks: ").append(remarks).append("\n\n");
		body.append("Please contact the Scholarship Office for further details.\n\n");
		body.append("Regards,\nSPRMS Team");

		message.setText(body.toString());
		_mailSender.send(message);
		logger.info("Legal case forwarded email sent to student: {}", toEmail);
	}

	// email service to send scholarship withdrawal resolution letter with PDF
	// attachment
	public void sendScholarshipResolutionLetterEmailWithAttachment(String toEmail, String studentName, String requestId,
			String resolutionType, String refundAmount, String currency, String paymentHistoryText, byte[] pdfContent,
			String pdfFileName) {

		logger.info("@@@Calling sendScholarshipResolutionLetterEmailWithAttachment proc...............");

		try {
			MimeMessage message = _mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

			helper.setTo(toEmail);
			helper.setSubject("Scholarship Refund Resolution - Case Resolved");

			// Format email body with professional resolution letter format
			String emailBody = "Dear " + studentName + ",\n\n" + "Subject: Scholarship Refund Resolution\n\n"
					+ "This is to certify that your scholarship refund case has been successfully completed and resolved.\n\n"
					+ "Request ID: " + requestId + "\n" + "Resolution Type: " + resolutionType + "\n"
					+ "Status: RESOLVED\n" + "Final Refund Amount: " + refundAmount + " " + currency + "\n\n"
					+ "Thank you for completing all refund obligations under the scholarship withdrawal process. If you have any queries,\n"
					+ "please contact the Scholarship Office.\n\n" + "Regards,\n\n" + "Scholarship Focal Officer\n"
					+ "SPRMS - Scholarship Program Management System";

			helper.setText(emailBody);

			// Add PDF attachment
			helper.addAttachment(pdfFileName, new ByteArrayResource(pdfContent));

			_mailSender.send(message);
			logger.info("Scholarship resolution letter email with attachment sent to student: {}", toEmail);

		} catch (MessagingException e) {
			logger.error("Error sending resolution letter email with attachment to {}: {}", toEmail, e.getMessage(), e);
			throw new RuntimeException("Failed to send email with attachment", e);
		}
	}

	// send email reset url to user to reset password
	public void sendPasswordResetEmail(String email, String token) {

		logger.info("@@@sendPasswordResetEmail is called.........");
		
		//email base url
		//String resetLink = "http://localhost:8080/reset-password?token=" + token;
		String resetLink = systemUrl + "/user/reset-password?token=" + token;

		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(email);
		message.setSubject("Password Reset Request");
		message.setText("Click the link below to reset your password:\n\n" + resetLink
				+ "\n\nThis link will expire in 1 hour.");

		sendEmail(message);
	}

	// send refund balance reminder email to student
	public void sendRefundBalanceReminderToStudent(String toEmail, String studentName, String requestId,
			String totalOwedAmount, String paidAmount, String outstandingBalance, int daysUntilDeadline) {

		logger.info("@@@Calling sendRefundBalanceReminderToStudent for request ID: " + requestId);

		try {
			MimeMessage mimeMessage = _mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

			helper.setTo(toEmail);
			helper.setSubject("SPRMS - Payment Reminder: Outstanding Refund Balance");

			String htmlContent = "<html><body>" + "<p>Dear " + studentName + ",</p>" + "<p>This is a reminder that you have an outstanding refund balance that needs to be paid.</p>"
					+ "<table style='border-collapse: collapse; margin: 20px 0;'>"
					+ "<tr style='background-color: #f0f0f0;'>"
					+ "<th style='border: 1px solid #999; padding: 10px;'>Total Owed Amount</th>"
					+ "<th style='border: 1px solid #999; padding: 10px;'>Amount Paid</th>"
					+ "<th style='border: 1px solid #999; padding: 10px;'>Outstanding Balance</th>"
					+ "</tr>"
					+ "<tr>"
					+ "<td style='border: 1px solid #999; padding: 10px;'>" + totalOwedAmount + "</td>"
					+ "<td style='border: 1px solid #999; padding: 10px;'>" + paidAmount + "</td>"
					+ "<td style='border: 1px solid #999; padding: 10px;'>" + outstandingBalance + "</td>"
					+ "</tr>"
					+ "</table>"
					+ "<p><strong>Request ID:</strong> " + requestId + "</p>"
					+ "<p><strong>Days Until Payment Deadline:</strong> " + daysUntilDeadline + " days</p>"
					+ "<p>Please make the payment before the deadline to avoid further action.</p>"
					+ "<p>If you have any questions, please contact the administration office.</p>"
					+ "<p>Regards,<br>SPRMS Team</p>"
					+ "</body></html>";

			helper.setText(htmlContent, true);

			_mailSender.send(mimeMessage);
		} catch (MessagingException e) {
			logger.error("Error sending refund balance reminder to student: " + toEmail, e);
		}
	}

	// send refund balance reminder email to focal officer
	public void sendRefundBalanceReminderToFocalOfficer(String toEmail, String focalOfficerName, String studentName,
			String requestId, String totalOwedAmount, String paidAmount, String outstandingBalance, int daysUntilDeadline) {

		logger.info("@@@Calling sendRefundBalanceReminderToFocalOfficer for request ID: " + requestId);

		try {
			MimeMessage mimeMessage = _mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

			helper.setTo(toEmail);
			helper.setSubject("SPRMS - Payment Reminder: Student Outstanding Refund Balance");

			String htmlContent = "<html><body>" + "<p>Dear " + focalOfficerName + ",</p>"
					+ "<p>This is a reminder that student " + studentName + " has an outstanding refund balance.</p>"
					+ "<table style='border-collapse: collapse; margin: 20px 0;'>"
					+ "<tr style='background-color: #f0f0f0;'>"
					+ "<th style='border: 1px solid #999; padding: 10px;'>Request ID</th>"
					+ "<th style='border: 1px solid #999; padding: 10px;'>Student Name</th>"
					+ "<th style='border: 1px solid #999; padding: 10px;'>Total Owed</th>"
					+ "<th style='border: 1px solid #999; padding: 10px;'>Amount Paid</th>"
					+ "<th style='border: 1px solid #999; padding: 10px;'>Outstanding Balance</th>"
					+ "</tr>"
					+ "<tr>"
					+ "<td style='border: 1px solid #999; padding: 10px;'>" + requestId + "</td>"
					+ "<td style='border: 1px solid #999; padding: 10px;'>" + studentName + "</td>"
					+ "<td style='border: 1px solid #999; padding: 10px;'>" + totalOwedAmount + "</td>"
					+ "<td style='border: 1px solid #999; padding: 10px;'>" + paidAmount + "</td>"
					+ "<td style='border: 1px solid #999; padding: 10px;'>" + outstandingBalance + "</td>"
					+ "</tr>"
					+ "</table>"
					+ "<p><strong>Days Until Payment Deadline:</strong> " + daysUntilDeadline + " days</p>"
					+ "<p>Please ensure the student makes the payment before the deadline.</p>"
					+ "<p>For more details, please check the SPRMS system.</p>"
					+ "<p>Regards,<br>SPRMS Team</p>"
					+ "</body></html>";

			helper.setText(htmlContent, true);

			_mailSender.send(mimeMessage);
		} catch (MessagingException e) {
			logger.error("Error sending refund balance reminder to focal officer: " + toEmail, e);
		}
	}
}
