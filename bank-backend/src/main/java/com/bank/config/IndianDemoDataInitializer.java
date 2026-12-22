package com.bank.config;

import com.bank.entity.Account;
import com.bank.entity.Bank;
import com.bank.entity.Customer;
import com.bank.entity.Ledger;
import com.bank.entity.Role;
import com.bank.entity.Status;
import com.bank.entity.Transaction;
import com.bank.entity.UpiProfile;
import com.bank.entity.User;
import com.bank.ledger.EntryType;
import com.bank.repository.AccountRepository;
import com.bank.repository.BankRepository;
import com.bank.repository.CustomerRepository;
import com.bank.repository.LedgerRepository;
import com.bank.repository.RoleRepository;
import com.bank.repository.TransactionRepository;
import com.bank.repository.UpiRepository;
import com.bank.repository.UserRepository;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds realistic, double-entry balanced Indian banking demo data when running under the {@code h2}
 * profile only. Never runs against PostgreSQL or production environments.
 */
@Component
@Profile("h2")
@RequiredArgsConstructor
@Slf4j
public class IndianDemoDataInitializer implements CommandLineRunner {

  private final RoleRepository roleRepository;
  private final UserRepository userRepository;
  private final BankRepository bankRepository;
  private final CustomerRepository customerRepository;
  private final AccountRepository accountRepository;
  private final UpiRepository upiProfileRepository;
  private final TransactionRepository transactionRepository;
  private final LedgerRepository ledgerRepository;
  private final PasswordEncoder passwordEncoder;

  @Override
  @Transactional
  public void run(String... args) {
    if (userRepository.count() > 0) {
      return;
    }

    // 1. Roles
    Arrays.stream(Role.RoleName.values()).forEach(roleName -> {
      if (roleRepository.findByName(roleName).isEmpty()) {
        Role role = new Role();
        role.setName(roleName);
        roleRepository.save(role);
      }
    });

    Role adminRole = getRole(Role.RoleName.ROLE_ADMIN);
    Role managerRole = getRole(Role.RoleName.ROLE_MANAGER);
    Role customerManagerRole = getRole(Role.RoleName.ROLE_CUSTOMER_MANAGER);
    Role auditorRole = getRole(Role.RoleName.ROLE_AUDITOR);
    Role userRole = getRole(Role.RoleName.ROLE_USER);

    // 2. Staff Accounts (Indian names & emails)
    createUser("admin", "vikram.nair@ledgerlypay.in", "admin123", "Vikramaditya Nair", "+919820110001", adminRole);
    createUser("manager", "ananya.deshmukh@ledgerlypay.in", "manager123", "Ananya Deshmukh", "+919820110002", managerRole);
    createUser("custmgr", "siddharth.kulkarni@ledgerlypay.in", "custmgr123", "Siddharth Kulkarni", "+919820110003", customerManagerRole);
    createUser("auditor", "meera.krishnan@ledgerlypay.in", "auditor123", "Meera Krishnan", "+919820110004", auditorRole);

    // 3. Indian Banks
    Bank hdfc = bankRepository.save(Bank.builder()
        .id("HDFC_DELHI_001")
        .bankName("HDFC Bank")
        .branch("Connaught Place")
        .ifscCode("HDFC0000123")
        .city("New Delhi")
        .state("Delhi")
        .branchAddress("Block B, Inner Circle, Connaught Place, New Delhi 110001")
        .build());

    Bank sbi = bankRepository.save(Bank.builder()
        .id("SBI_BLR_001")
        .bankName("State Bank of India")
        .branch("Koramangala 4th Block")
        .ifscCode("SBIN0004567")
        .city("Bengaluru")
        .state("Karnataka")
        .branchAddress("80 Feet Road, Koramangala, Bengaluru 560034")
        .build());

    Bank icici = bankRepository.save(Bank.builder()
        .id("ICICI_MUM_001")
        .bankName("ICICI Bank")
        .branch("Bandra Kurla Complex")
        .ifscCode("ICIC0000890")
        .city("Mumbai")
        .state("Maharashtra")
        .branchAddress("ICICI Towers, BKC, Bandra East, Mumbai 400051")
        .build());

    // 4. System Treasury Account (ensures double-entry opening balances sum to zero globally)
    Customer treasuryCustomer = customerRepository.save(Customer.builder()
        .id("CUST_TREASURY")
        .fullName("LedgerlyPay Reserve Treasury")
        .email("treasury@ledgerlypay.in")
        .phoneNumber("+919800000000")
        .age(35)
        .address("Mumbai Financial Hub, Maharashtra")
        .kycStatus(Status.COMPLETED)
        .customerStatus(Status.ACTIVE)
        .build());

    Account treasury = accountRepository.save(Account.builder()
        .accountNumber("99900000000001")
        .currencyCode("INR")
        .balance(BigDecimal.ZERO)
        .status(Status.ACTIVE)
        .bank(hdfc)
        .customer(treasuryCustomer)
        .build());

    // 5. Realistic Indian Customers, Users, Accounts & UPI Profiles
    Account aaravAcc = seedCustomerAccount(
        "aarav", "aarav.sharma@example.in", "password123", "Aarav Sharma", "+919811223301",
        "CUST_IN_001", 26, "Sector Alpha-1, Greater Noida, Uttar Pradesh",
        hdfc, "50100234890123", "aarav.sharma@okhdfcbank", userRole);

    Account priyaAcc = seedCustomerAccount(
        "priya", "priya.menon@example.in", "password123", "Priya Menon", "+919845667702",
        "CUST_IN_002", 29, "12th Main, Indiranagar, Bengaluru, Karnataka",
        sbi, "30900456120987", "priya.menon@oksbi", userRole);

    Account rohanAcc = seedCustomerAccount(
        "rohan", "rohan.verma@example.in", "password123", "Rohan Verma", "+919820334403",
        "CUST_IN_003", 31, "Hiranandani Gardens, Powai, Mumbai, Maharashtra",
        icici, "00040567891234", "rohan.verma@okicici", userRole);

    Account kavyaAcc = seedCustomerAccount(
        "kavya", "kavya.iyer@example.in", "password123", "Kavya Iyer", "+919840556604",
        "CUST_IN_004", 27, "Sardar Patel Road, Adyar, Chennai, Tamil Nadu",
        hdfc, "50100987654321", "kavya.iyer@okhdfcbank", userRole);

    // 5b. Pending KYC customer so Customer Manager's review queue shows real action items
    User nehaUser = createUser("neha", "neha.joshi@example.in", "password123", "Neha Joshi", "+919822334405", userRole);
    customerRepository.save(Customer.builder()
        .id("CUST_IN_005")
        .fullName("Neha Joshi")
        .email("neha.joshi@example.in")
        .phoneNumber("+919822334405")
        .age(25)
        .address("Koregaon Park, Pune, Maharashtra")
        .kycStatus(Status.PENDING)
        .customerStatus(Status.ACTIVE)
        .user(nehaUser)
        .build());

    // 6. Balanced Opening Balances (Treasury DEBIT -> Customer CREDIT)
    postTransfer(treasury, aaravAcc, new BigDecimal("185000.00"), "OPEN-AARAV-001");
    postTransfer(treasury, priyaAcc, new BigDecimal("240000.00"), "OPEN-PRIYA-001");
    postTransfer(treasury, rohanAcc, new BigDecimal("315000.00"), "OPEN-ROHAN-001");
    postTransfer(treasury, kavyaAcc, new BigDecimal("152000.00"), "OPEN-KAVYA-001");

    // 7. Realistic Inter-Customer & UPI Transfers (every transfer posts paired DEBIT + CREDIT)
    postTransfer(aaravAcc, priyaAcc, new BigDecimal("18500.00"), "TXN-IN-1001");
    postTransfer(priyaAcc, rohanAcc, new BigDecimal("24000.00"), "TXN-IN-1002");
    postTransfer(rohanAcc, kavyaAcc, new BigDecimal("12750.00"), "TXN-IN-1003");
    postTransfer(kavyaAcc, aaravAcc, new BigDecimal("6400.00"), "TXN-IN-1004");
    postTransfer(aaravAcc, rohanAcc, new BigDecimal("15000.00"), "TXN-IN-1005");
    postTransfer(priyaAcc, kavyaAcc, new BigDecimal("9200.00"), "TXN-IN-1006");

    log.info("Seeded H2 Indian banking demo data: 3 banks, 4 staff users, 4 customers, 10 balanced ledger transfers.");
  }

  private Role getRole(Role.RoleName roleName) {
    return roleRepository.findByName(roleName).orElseThrow();
  }

  private User createUser(
      String username, String email, String rawPassword, String fullName, String phone, Role role) {
    User user = new User();
    user.setUsername(username);
    user.setEmail(email);
    user.setPassword(passwordEncoder.encode(rawPassword));
    user.setFullName(fullName);
    user.setPhoneNumber(phone);
    user.setActive(true);
    user.setLocked(false);
    user.setRoles(Set.of(role));
    return userRepository.save(user);
  }

  private Account seedCustomerAccount(
      String username,
      String email,
      String rawPassword,
      String fullName,
      String phone,
      String customerId,
      int age,
      String address,
      Bank bank,
      String accountNumber,
      String upiId,
      Role role) {
    User user = createUser(username, email, rawPassword, fullName, phone, role);

    Customer customer = customerRepository.save(Customer.builder()
        .id(customerId)
        .fullName(fullName)
        .email(email)
        .phoneNumber(phone)
        .age(age)
        .address(address)
        .kycStatus(Status.COMPLETED)
        .customerStatus(Status.ACTIVE)
        .user(user)
        .build());

    Account account = accountRepository.save(Account.builder()
        .accountNumber(accountNumber)
        .currencyCode("INR")
        .balance(BigDecimal.ZERO)
        .status(Status.ACTIVE)
        .bank(bank)
        .customer(customer)
        .build());

    upiProfileRepository.save(UpiProfile.builder()
        .upiId(upiId)
        .linkedAccount(account)
        .status(Status.ACTIVE)
        .build());

    return account;
  }

  private void postTransfer(Account sender, Account receiver, BigDecimal amount, String refId) {
    Transaction txn = Transaction.builder()
        .senderAccount(sender)
        .receiverAccount(receiver)
        .senderBank(sender.getBank())
        .receiverBank(receiver.getBank())
        .senderName(sender.getCustomer().getFullName())
        .senderAccountNumber(sender.getAccountNumber())
        .senderEmail(sender.getCustomer().getEmail())
        .senderBankName(sender.getBank().getBankName())
        .receiverName(receiver.getCustomer().getFullName())
        .receiverAccountNumber(receiver.getAccountNumber())
        .receiverEmail(receiver.getCustomer().getEmail())
        .receiverBankName(receiver.getBank().getBankName())
        .amount(amount)
        .status(Status.SUCCESS)
        .build();
    transactionRepository.save(txn);

    ledgerRepository.save(new Ledger(sender, amount, refId, EntryType.DEBIT));
    ledgerRepository.save(new Ledger(receiver, amount, refId, EntryType.CREDIT));
  }
}
