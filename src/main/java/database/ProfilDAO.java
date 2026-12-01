package main.java.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ProfilDAO {

    // Mengembalikan null jika berhasil, atau pesan kesalahan.
    // passwordBaru boleh null (password tidak diganti). Username tidak pernah diubah.
    public static String ubahProfil(boolean developer, String username, String passwordLama,
            String emailBaru, String passwordBaru) throws SQLException {
        String tabel = developer ? "developer" : "pembeli"; // nilai tetap, bukan input pengguna
        try (Connection conn = PostgreSQLConnection.getConnection()) {
            String hashLama;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT password FROM " + tabel + " WHERE LOWER(username) = LOWER(?)")) {
                ps.setString(1, username);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return "Akun tidak ditemukan.";
                    }
                    hashLama = rs.getString(1);
                }
            }
            if (!PasswordUtil.cocok(passwordLama, hashLama)) {
                return "Password saat ini salah.";
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT 1 FROM " + tabel
                            + " WHERE LOWER(email) = LOWER(?) AND LOWER(username) <> LOWER(?)")) {
                ps.setString(1, emailBaru);
                ps.setString(2, username);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return "Email sudah dipakai akun lain.";
                    }
                }
            }
            String hashBaru = (passwordBaru == null) ? hashLama : PasswordUtil.untukDisimpan(passwordBaru);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE " + tabel + " SET email = ?, password = ? WHERE LOWER(username) = LOWER(?)")) {
                ps.setString(1, emailBaru);
                ps.setString(2, hashBaru);
                ps.setString(3, username);
                ps.executeUpdate();
            }
            return null;
        }
    }
}