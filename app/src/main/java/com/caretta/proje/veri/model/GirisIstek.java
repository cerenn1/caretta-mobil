package com.caretta.proje.veri.model;

/** Giris (login) ekraninin backend'e gonderdigi istek govdesi. */
public class GirisIstek {

    private String email;
    private String password;

    public GirisIstek() {
    }

    public GirisIstek(String email, String password) {
        this.email = email;
        this.password = password;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
