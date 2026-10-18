package com.clouddesk.organization;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class OrganizationExceptionHandler {

    @ExceptionHandler(OrganizationOwnershipException.class)
    ResponseEntity<ProblemDetail> ownedOrganization(OrganizationOwnershipException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(DuplicateOrganizationMembershipException.class)
    ResponseEntity<ProblemDetail> duplicateMembership(DuplicateOrganizationMembershipException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(InvalidMembershipRoleException.class)
    ResponseEntity<ProblemDetail> invalidMembershipRole(InvalidMembershipRoleException exception) {
        return problem(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(OrganizationMemberNotFoundException.class)
    ResponseEntity<ProblemDetail> memberNotFound(OrganizationMemberNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(OrganizationMembershipNotFoundException.class)
    ResponseEntity<ProblemDetail> membershipNotFound(OrganizationMembershipNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(OrganizationOwnerMutationException.class)
    ResponseEntity<ProblemDetail> ownerMutation(OrganizationOwnerMutationException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(InvalidOwnershipTransferException.class)
    ResponseEntity<ProblemDetail> invalidOwnershipTransfer(InvalidOwnershipTransferException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(DuplicateOrganizationInvitationException.class)
    ResponseEntity<ProblemDetail> duplicateInvitation(DuplicateOrganizationInvitationException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(OrganizationInvitationNotFoundException.class)
    ResponseEntity<ProblemDetail> invitationNotFound(OrganizationInvitationNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(OrganizationInvitationExpiredException.class)
    ResponseEntity<ProblemDetail> invitationExpired(OrganizationInvitationExpiredException exception) {
        return problem(HttpStatus.GONE, exception.getMessage());
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        return ResponseEntity.status(status).body(problem);
    }
}
