package com.clouddesk.organization;

public record OwnershipTransferResponse(
        OrganizationMemberResponse previousOwner,
        OrganizationMemberResponse newOwner) {

    static OwnershipTransferResponse from(
            OrganizationMembership previousOwner,
            OrganizationMembership newOwner) {
        return new OwnershipTransferResponse(
                OrganizationMemberResponse.from(previousOwner),
                OrganizationMemberResponse.from(newOwner));
    }
}
