package main.java.database;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import main.java.model.Invoice;
import main.java.model.ProdukDigital;
import main.java.model.Pembayaran;
import main.java.model.Pembeli;

public class InvoiceDAO {
    private static final DateTimeFormatter FORMAT_TANGGAL = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    public static boolean simpan(Invoice inv, int poinDidapat) {
        try (Connection conn = PostgreSQLConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int pembeliId = idPembeli(conn, inv.getPembeli().getUsername());
                int pembayaranId = idPembayaran(conn, inv.getPembayaran().getMetodePembayaran());

                int invoiceId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO invoice (invoice_no, tanggal, pembeli_id, pembayaran_id, "
                                + "subtotal, ppn, total_tagihan, poin_didapat) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id")) {
                    ps.setString(1, inv.getInvoiceNo());
                    ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.parse(inv.getTanggal(), FORMAT_TANGGAL)));
                    ps.setInt(3, pembeliId);
                    ps.setInt(4, pembayaranId);
                    ps.setDouble(5, inv.getSubtotal());
                    ps.setDouble(6, inv.getPPN());
                    ps.setDouble(7, inv.getTotalTagihan());
                    ps.setInt(8, poinDidapat);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        invoiceId = rs.getInt(1);
                    }
                }

                for (ProdukDigital p : inv.getListProduk()) {
                    int produkId = idProduk(conn, p.getKodeProduk());
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO invoice_item (invoice_id, produk_id, harga_saat_beli) VALUES (?, ?, ?)")) {
                        ps.setInt(1, invoiceId);
                        ps.setInt(2, produkId);
                        ps.setDouble(3, p.getHarga());
                        ps.executeUpdate();
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE pembeli SET poin_stream = ? WHERE id = ?")) {
                    ps.setInt(1, inv.getPembeli().getPoinStream());
                    ps.setInt(2, pembeliId);
                    ps.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException | RuntimeException e) {
            System.out.println("[ERROR] Gagal menyimpan invoice: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    private static int idPembeli(Connection conn, String username) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id FROM pembeli WHERE LOWER(username) = LOWER(?)")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        throw new SQLException("Pembeli tidak ditemukan: " + username);
    }

    private static int idProduk(Connection conn, String kode) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id FROM produk_digital WHERE kode_produk = ?")) {
            ps.setString(1, kode);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        throw new SQLException("Produk tidak ditemukan: " + kode);
    }

    private static int idPembayaran(Connection conn, String metode) throws SQLException {
        String bersih = metode.trim();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id FROM pembayaran WHERE LOWER(metode_pembayaran) = LOWER(?)")) {
            ps.setString(1, bersih);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO pembayaran (metode_pembayaran) VALUES (?) RETURNING id")) {
            ps.setString(1, bersih);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // Riwayat pembelian satu pembeli, terbaru di atas.
    // Harga memakai harga_saat_beli, jadi nominal lama tidak berubah walau harga produk diubah developer.
    public static ArrayList<Invoice> muatRiwayat(Pembeli pembeli) throws SQLException {
        String sql = "SELECT i.id, i.invoice_no, i.tanggal, m.metode_pembayaran, "
                + "p.kode_produk, p.judul, ii.harga_saat_beli "
                + "FROM invoice i "
                + "JOIN pembeli b ON b.id = i.pembeli_id "
                + "JOIN pembayaran m ON m.id = i.pembayaran_id "
                + "JOIN invoice_item ii ON ii.invoice_id = i.id "
                + "JOIN produk_digital p ON p.id = ii.produk_id "
                + "WHERE LOWER(b.username) = LOWER(?) "
                + "ORDER BY i.tanggal DESC, i.id DESC";
        Map<Integer, Invoice> hasil = new LinkedHashMap<>();
        try (Connection conn = PostgreSQLConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pembeli.getUsername());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    Invoice inv = hasil.get(id);
                    if (inv == null) {
                        inv = new Invoice(rs.getString("invoice_no"),
                                rs.getTimestamp("tanggal").toLocalDateTime().format(FORMAT_TANGGAL),
                                pembeli, new Pembayaran(rs.getString("metode_pembayaran")));
                        hasil.put(id, inv);
                    }
                    inv.tambahProduk(new ProdukDigital(rs.getString("kode_produk"),
                            rs.getString("judul"), null, rs.getDouble("harga_saat_beli")));
                }
            }
        }
        return new ArrayList<>(hasil.values());
    }
}