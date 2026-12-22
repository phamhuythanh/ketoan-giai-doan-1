package vn.ketoan.fiscal;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

/** Chế độ kế toán (TT133 / TT200 / TT99). Chỉ đọc. */
@Entity
@Immutable
@Table(name = "accounting_regime")
public class AccountingRegime {

    @Id
    @Column(name = "code", length = 10)
    private String code;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "legal_basis", nullable = false, length = 255)
    private String legalBasis;

    @Column(name = "year_start_from")
    private LocalDate yearStartFrom;

    @Column(name = "year_start_to")
    private LocalDate yearStartTo;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected AccountingRegime() {
    }

    /** Chế độ này có được áp dụng cho năm tài chính bắt đầu vào ngày đã cho không. */
    public boolean appliesToYearStarting(LocalDate start) {
        return (yearStartFrom == null || !start.isBefore(yearStartFrom))
                && (yearStartTo == null || !start.isAfter(yearStartTo));
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getLegalBasis() {
        return legalBasis;
    }

    public LocalDate getYearStartFrom() {
        return yearStartFrom;
    }

    public LocalDate getYearStartTo() {
        return yearStartTo;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
