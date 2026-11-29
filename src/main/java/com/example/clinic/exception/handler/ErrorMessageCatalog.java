package com.example.clinic.exception.handler;

import com.example.clinic.exception.BusinessRuleException;
import com.example.clinic.exception.ConflictException;
import com.example.clinic.exception.DuplicateResourceException;
import com.example.clinic.exception.ErrorCode;
import com.example.clinic.exception.InvalidCredentialsException;
import com.example.clinic.exception.InvalidStatusTransitionException;
import com.example.clinic.exception.InvoiceNotEditableException;
import com.example.clinic.exception.PaymentExceedsBalanceException;
import com.example.clinic.exception.ResourceNotFoundException;
import com.example.clinic.exception.UnauthorizedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.Locale;

/**
 * Single place that decides what an exception means to the user.
 *
 * <p>Service exceptions keep their technical messages for logs. This catalog
 * translates them into a stable {@link ErrorCode} and a short, actionable
 * message that is safe to return in an API response.</p>
 */
public final class ErrorMessageCatalog {

    private ErrorMessageCatalog() {}

    public record ErrorDetails(ErrorCode code, String message) {}

    public static ErrorDetails forException(Exception ex) {
        if (ex instanceof InvalidCredentialsException) {
            return invalidCredentials(ex);
        }
        if (ex instanceof UnauthorizedException) {
            return unauthenticated();
        }
        if (ex instanceof AuthorizationDeniedException) {
            return forbidden();
        }
        if (ex instanceof ResourceNotFoundException) {
            return resourceNotFound(ex);
        }
        if (ex instanceof DuplicateResourceException) {
            return new ErrorDetails(ErrorCode.DUPLICATE_RESOURCE,
                    "A record with those details already exists.");
        }
        if (ex instanceof ConflictException) {
            return new ErrorDetails(ErrorCode.SCHEDULE_CONFLICT,
                    "That time slot is already booked. Please choose another time.");
        }
        if (ex instanceof InvoiceNotEditableException) {
            return new ErrorDetails(ErrorCode.INVOICE_NOT_EDITABLE,
                    "This invoice can't be changed in its current status.");
        }
        if (ex instanceof PaymentExceedsBalanceException) {
            return new ErrorDetails(ErrorCode.PAYMENT_EXCEEDS_BALANCE,
                    "That payment is more than the remaining balance.");
        }
        if (ex instanceof InvalidStatusTransitionException) {
            return new ErrorDetails(ErrorCode.INVALID_STATUS_TRANSITION,
                    "That status change isn't allowed for this record.");
        }
        if (ex instanceof BusinessRuleException) {
            return businessRule(ex);
        }
        if (ex instanceof MethodArgumentNotValidException) {
            return new ErrorDetails(ErrorCode.VALIDATION_FAILED,
                    "Please check the highlighted fields and try again.");
        }
        return new ErrorDetails(ErrorCode.INTERNAL_ERROR,
                "Something went wrong. Please try again.");
    }

    /** Used by both MVC advice and the Spring Security entry point. */
    public static ErrorDetails unauthenticated() {
        return new ErrorDetails(ErrorCode.UNAUTHENTICATED,
                "Your session has expired. Please sign in again.");
    }

    /** Used by both MVC advice and the Spring Security access denied handler. */
    public static ErrorDetails forbidden() {
        return new ErrorDetails(ErrorCode.FORBIDDEN,
                "You don't have access to perform this action.");
    }

    private static ErrorDetails invalidCredentials(Exception ex) {
        if (technicalMessage(ex).contains("refresh token")) {
            return new ErrorDetails(ErrorCode.UNAUTHENTICATED,
                    "Your session has expired. Please sign in again.");
        }
        return new ErrorDetails(ErrorCode.INVALID_CREDENTIALS,
                "Incorrect username or password.");
    }

    private static ErrorDetails resourceNotFound(Exception ex) {
        String message = technicalMessage(ex);

        if (message.contains("patient")) {
            return new ErrorDetails(ErrorCode.PATIENT_NOT_FOUND,
                    "We couldn't find that patient.");
        }
        if (message.contains("appointment")) {
            return new ErrorDetails(ErrorCode.APPOINTMENT_NOT_FOUND,
                    "We couldn't find that appointment.");
        }
        if (message.contains("invoice")) {
            return new ErrorDetails(ErrorCode.INVOICE_NOT_FOUND,
                    "We couldn't find that invoice.");
        }
        if (message.contains("note")) {
            return new ErrorDetails(ErrorCode.NOTE_NOT_FOUND,
                    "We couldn't find that note.");
        }
        if (message.contains("operation")) {
            return new ErrorDetails(ErrorCode.OPERATION_NOT_FOUND,
                    "We couldn't find that operation.");
        }
        if (message.contains("expense")) {
            return new ErrorDetails(ErrorCode.EXPENSE_NOT_FOUND,
                    "We couldn't find that expense.");
        }
        if (message.contains("file")) {
            return new ErrorDetails(ErrorCode.FILE_NOT_FOUND,
                    "We couldn't find that file.");
        }
        if (message.contains("doctor") || message.contains("user")) {
            return new ErrorDetails(ErrorCode.USER_NOT_FOUND,
                    "We couldn't find that account.");
        }
        return new ErrorDetails(ErrorCode.RESOURCE_NOT_FOUND,
                "We couldn't find what you were looking for.");
    }

    private static ErrorDetails businessRule(Exception ex) {
        String message = technicalMessage(ex);

        if (message.contains("appointment does not belong")) {
            return rule("That appointment isn't linked to this patient.");
        }
        if (message.contains("only edit your own")
                || message.contains("only delete your own")
                || message.contains("only update status of your own")) {
            return rule("You can only change your own " + ownedRecord(message) + ".");
        }
        if (message.contains("cannot edit an appointment with status")) {
            return rule("This appointment can't be edited in its current status.");
        }
        if (message.contains("cannot cancel a completed appointment")) {
            return rule("Completed appointments can't be cancelled.");
        }
        if (message.contains("cannot transition")) {
            return rule("That status change isn't allowed.");
        }
        if (message.contains("operation patient cannot be changed")) {
            return rule("The patient on an operation can't be changed.");
        }
        if (message.contains("cannot edit a completed operation")) {
            return rule("Completed operations can't be edited.");
        }
        if (message.contains("cannot delete a completed operation")) {
            return rule("Completed operations can't be deleted because medical records must be preserved.");
        }
        if (message.contains("cannot record payment for a cancelled invoice")) {
            return rule("Payments can't be recorded on a cancelled invoice.");
        }
        if (message.contains("invoice is already fully paid")) {
            return rule("This invoice is already fully paid.");
        }
        if (message.contains("cannot upload an empty file")) {
            return rule("Choose a file that isn't empty.");
        }
        if (message.contains("file size exceeds")) {
            return rule("That file is too large. Use a smaller file.");
        }
        if (message.contains("file type not allowed")) {
            return rule("That file type isn't supported. Use JPG, PNG, WEBP, or DICOM.");
        }
        if (message.contains("could not save file")) {
            return rule("The file couldn't be saved. Please try again.");
        }
        return rule("That change isn't allowed. Check the details and try again.");
    }

    private static ErrorDetails rule(String message) {
        return new ErrorDetails(ErrorCode.BUSINESS_RULE_VIOLATION, message);
    }

    private static String ownedRecord(String message) {
        if (message.contains("note")) {
            return "notes";
        }
        if (message.contains("expense")) {
            return "expenses";
        }
        if (message.contains("operation")) {
            return "operations";
        }
        if (message.contains("x-ray") || message.contains("xray")) {
            return "x-rays";
        }
        return "records";
    }

    private static String technicalMessage(Exception ex) {
        return ex.getMessage() == null ? "" : ex.getMessage().toLowerCase(Locale.ROOT);
    }
}
