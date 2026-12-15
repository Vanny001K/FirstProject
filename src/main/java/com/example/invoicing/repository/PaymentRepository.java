package com.example.invoicing.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.invoicing.dto.PaymentReportDTO;
import com.example.invoicing.entity.Customer;
import com.example.invoicing.entity.Payment;

public interface PaymentRepository extends JpaRepository<Payment, Long>{
    @EntityGraph(attributePaths = {"customer"})
    List<Payment> findByCustomerId(Long customerId);

    Optional<Payment> findFirstByCustomerIdOrderByPaymentDateDescIdDesc(Long customerId);

    @EntityGraph(attributePaths = {"customer"})
    Page<Payment> findByCustomerId(Long customerId, Pageable pageable);
//    List<Payment> findBySaleId(Long saleId);
    List<Payment> findByCustomer(Customer customerId);
    List<Payment> findBySale_Id(Long saleId);

    @Query("""
    	    SELECT new com.example.invoicing.dto.PaymentReportDTO(
    	        p.id,
    	        c.name,
    	        p.amount,
    	        p.remark,
    	        p.paymentDate
    	    )
    	    FROM Payment p
    	    JOIN p.customer c
    	    ORDER BY p.paymentDate DESC
    	""")
    	List<PaymentReportDTO> findAllPaymentReport();

    @Query(value = """
            SELECT new com.example.invoicing.dto.PaymentReportDTO(
                p.id,
                c.name,
                p.amount,
                p.remark,
                p.paymentDate
            )
            FROM Payment p
            JOIN p.customer c
            WHERE p.paymentDate >= :start
              AND p.paymentDate < :end
              AND (
                    :search = ''
                    OR LOWER(c.name) LIKE CONCAT('%', :search, '%')
                    OR LOWER(COALESCE(p.remark, '')) LIKE CONCAT('%', :search, '%')
                    OR (:matchPaymentId = true AND p.id = :paymentId)
              )
            """,
            countQuery = """
                    SELECT COUNT(p)
                    FROM Payment p
                    JOIN p.customer c
                    WHERE p.paymentDate >= :start
                      AND p.paymentDate < :end
                      AND (
                            :search = ''
                            OR LOWER(c.name) LIKE CONCAT('%', :search, '%')
                            OR LOWER(COALESCE(p.remark, '')) LIKE CONCAT('%', :search, '%')
                            OR (:matchPaymentId = true AND p.id = :paymentId)
                      )
                    """)
    Page<PaymentReportDTO> findPaymentReportsByRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("search") String search,
            @Param("matchPaymentId") boolean matchPaymentId,
            @Param("paymentId") long paymentId,
            Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(p.amount), 0)
            FROM Payment p
            JOIN p.customer c
            WHERE p.paymentDate >= :start
              AND p.paymentDate < :end
              AND (
                    :search = ''
                    OR LOWER(c.name) LIKE CONCAT('%', :search, '%')
                    OR LOWER(COALESCE(p.remark, '')) LIKE CONCAT('%', :search, '%')
                    OR (:matchPaymentId = true AND p.id = :paymentId)
              )
            """)
    BigDecimal sumPaymentReportsByRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("search") String search,
            @Param("matchPaymentId") boolean matchPaymentId,
            @Param("paymentId") long paymentId);


}
