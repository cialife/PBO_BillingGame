package main.java.controller;

import java.sql.SQLException;

import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import main.java.database.ProfilDAO;
import main.java.model.Developer;
import main.java.model.Pembeli;
import main.java.model.Pengguna;

public class ProfilDialog {
    private static final int MIN_PASSWORD = 6;

    private ProfilDialog() {
    }

    // true jika profil berhasil diperbarui
    public static boolean tampilkan(Pengguna p) {
        boolean developer = p instanceof Developer;

        TextField fUsername = new TextField(p.getUsername());
        fUsername.setDisable(true); // username tidak dapat diubah
        TextField fEmail = new TextField(p.getEmail());
        PasswordField fLama = new PasswordField();
        PasswordField fBaru = new PasswordField();
        PasswordField fKonfirmasi = new PasswordField();
        fBaru.setPromptText("Kosongkan jika tidak diganti");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);

        javafx.scene.layout.ColumnConstraints kolomLabel = new javafx.scene.layout.ColumnConstraints();
        javafx.scene.layout.ColumnConstraints kolomInput = new javafx.scene.layout.ColumnConstraints();
        kolomInput.setMinWidth(280);
        kolomInput.setPrefWidth(280);
        kolomInput.setHgrow(javafx.scene.layout.Priority.ALWAYS);
        grid.getColumnConstraints().addAll(kolomLabel, kolomInput);

        int baris = 0;
        grid.addRow(baris++, new Label("Username"), fUsername);
        if (developer) {
            TextField fNama = new TextField(((Developer) p).getNamaDeveloper());
            fNama.setDisable(true);
            grid.addRow(baris++, new Label("Nama Developer"), fNama);
        }
        grid.addRow(baris++, new Label("Email"), fEmail);
        grid.addRow(baris++, new Label("Password saat ini"), fLama);
        grid.addRow(baris++, new Label("Password baru"), fBaru);
        grid.addRow(baris++, new Label("Konfirmasi password"), fKonfirmasi);

        Label lblError = new Label();
        lblError.setWrapText(true);
        lblError.setMaxWidth(380);
        lblError.setStyle("-fx-text-fill: red;");

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Profil");
        dialog.getDialogPane().setContent(new VBox(10, grid, lblError));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        boolean[] berhasil = { false };
        Button tombolOk = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        tombolOk.addEventFilter(ActionEvent.ACTION, ev -> {
            String email = fEmail.getText().trim();
            String baru = fBaru.getText();

            Pembeli cek = new Pembeli(); // hanya untuk memakai aturan validasi email di Pengguna
            cek.setEmail(email);

            String err = null;
            if (!cek.emailValid()) {
                err = "Format email tidak valid (contoh: nama@mail.com).";
            } else if (fLama.getText().isEmpty()) {
                err = "Password saat ini wajib diisi.";
            } else if (!baru.isEmpty() && baru.length() < MIN_PASSWORD) {
                err = "Password baru minimal " + MIN_PASSWORD + " karakter.";
            } else if (!baru.equals(fKonfirmasi.getText())) {
                err = "Konfirmasi password baru tidak sama.";
            } else {
                try {
                    err = ProfilDAO.ubahProfil(developer, p.getUsername(), fLama.getText(), email,
                            baru.isEmpty() ? null : baru);
                } catch (SQLException e) {
                    e.printStackTrace();
                    err = "Koneksi database gagal: " + e.getMessage();
                }
            }

            if (err != null) {
                lblError.setText(err);
                ev.consume(); // dialog tetap terbuka
            } else {
                p.setEmail(email);
                berhasil[0] = true;
            }
        });

        dialog.showAndWait();
        return berhasil[0];
    }
}