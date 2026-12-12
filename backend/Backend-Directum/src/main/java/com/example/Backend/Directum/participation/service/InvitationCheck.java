package com.example.Backend.Directum.participation.service;

/**
 * Звено цепочки проверок пригласительной ссылки (Chain of Responsibility).
 * Проверки можно переставлять и дополнять, не меняя публичный сервис.
 */
public interface InvitationCheck {

    InvitationCheck setNext(InvitationCheck next);

    void check(InvitationContext context);
}
