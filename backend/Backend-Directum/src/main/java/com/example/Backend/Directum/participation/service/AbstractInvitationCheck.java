package com.example.Backend.Directum.participation.service;

public abstract class AbstractInvitationCheck implements InvitationCheck {

    private InvitationCheck next;

    @Override
    public InvitationCheck setNext(InvitationCheck next) {
        this.next = next;
        return next;
    }

    protected void checkNext(InvitationContext context) {
        if (next != null) {
            next.check(context);
        }
    }
}
