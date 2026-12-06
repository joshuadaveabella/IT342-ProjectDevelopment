package edu.cit.abella.diladila.google;

/** The verified facts about a Google account that Dila-Dila uses. */
public record GoogleIdentity(String email, String name, String pictureUrl) {
}
