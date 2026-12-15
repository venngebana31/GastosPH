# Personal Expense Tracker

## Software Requirements Specification, System Architecture Document, and Database Design Document

**Document type:** Combined engineering specification\
**Project:** Personal Expense Tracker\
**Platform:** Native Android\
**Status:** Baseline specification for implementation planning\
**Version:** 1.0\
**Prepared:** 2026-12-15\
**Intended audience:** Android Studio coding agent, Android developer,
tester, and project owner

------------------------------------------------------------------------

# Document Control

## Purpose

This document consolidates the approved project requirements and
technical direction into three engineering documents:

1.  **Software Requirements Specification (SRS)** --- what the
    application must do and the quality constraints it must satisfy.
2.  **System Architecture Document (SAD)** --- how the application
    should be structured and how its components interact.
3.  **Database Design Document (DBD)** --- the proposed local data
    model, relationships, constraints, indexes, and migration
    expectations.

It is intended to be uploaded to an Android Studio coding agent as the
authoritative project specification.

## Authority and interpretation

-   Requirements explicitly confirmed by the project owner are marked
    **Confirmed**.
-   Technical designs that are necessary but have not yet been
    explicitly approved are marked **Proposed**.
-   Items that require a product or technical decision are marked **Open
    decision**.
-   No implementation, source file, database, build, or test is claimed
    to exist unless it has been inspected and verified.
-   When this document conflicts with older project discussions, the
    latest confirmed offline-only decisions in this document take
    precedence.
-   Do not silently change requirements. Record a proposed change and
    obtain approval before implementing it.

## Critical scope baseline

This is a **fully offline, single-user, single-device Android
application**.

There is: - No account registration or sign-in. - No email/password
authentication. - No cloud database. - No Firebase. - No automatic cloud
synchronization. - No multi-device synchronization. - No cloud OCR or
cloud AI dependency. - No requirement for an internet connection for
core application use.

Local encrypted backup and restore is required. A user may manually move
a backup file using a location selected through Android's document
picker, but the application itself does not upload or synchronize data
to a cloud service.

------------------------------------------------------------------------

# Part I --- Software Requirements Specification (SRS)

## 1. Introduction

### 1.1 Product purpose

The Personal Expense Tracker is a native Android application for an
individual to record and understand personal finances. It supports
income and expense tracking, multiple wallets with individual
currencies, category management, custom-period budgets, savings goals,
recurring transaction reminders, receipt scanning, financial reports,
recoverable transaction deletion, and encrypted local backup and
restore.

The product prioritizes: - Offline availability. - Privacy and local
ownership of financial records. - Financial calculation accuracy. -
Secure local data storage. - Straightforward and consistent user
experience. - Maintainable architecture and testability.

### 1.2 Product scope

The application runs on one Android device and stores its operational
data locally. Room backed by SQLite is the application-facing source of
truth.

The first-launch experience collects a small amount of optional profile
information, a required preferred currency, and a required app PIN.
Fingerprint unlock is optional and available only when supported by the
device and enrolled biometric configuration.

### 1.3 Intended users

-   One local user of the device.
-   No multi-user profiles or account switching are in scope.

### 1.4 Definitions

  -----------------------------------------------------------------------
  Term                                Definition
  ----------------------------------- -----------------------------------
  Wallet                              A local container representing
                                      cash, a bank account, or an
                                      e-wallet, with one currency.

  Transaction                         A financial event classified as
                                      income, expense, or (if approved
                                      and implemented) transfer.

  Receipt                             Metadata and file reference for a
                                      captured or imported receipt,
                                      associated with one expense
                                      transaction.

  Receipt item                        One line item extracted from or
                                      entered for a receipt. It is not an
                                      independent wallet transaction.

  Budget                              A spending limit over a defined
                                      date range, optionally scoped to a
                                      category and/or wallet.

  Savings goal                        A target amount tracked through
                                      explicit manual contributions.

  Recurring schedule                  A rule describing an expected
                                      repeating income or expense.

  Recurring occurrence                One expected instance generated
                                      from a recurring schedule.

  Trash                               A recoverable state for deleted
                                      transactions.

  Backup                              A manually exported, encrypted
                                      local file containing application
                                      data and required receipt files.
  -----------------------------------------------------------------------

### 1.5 Product constraints

-   Android only.
-   Native Kotlin application.
-   Jetpack Compose UI using Material 3.
-   Room/SQLite local persistence.
-   No cloud service dependency.
-   Core operations must function without internet access.
-   Financial values must not use binary floating-point arithmetic.
-   Receipt OCR must execute on-device using a bundled/offline-capable
    ML Kit text recognition dependency.
-   Database encryption and key lifecycle must be designed before real
    financial data is stored.

## 2. Overall description

### 2.1 Product perspective

The product is a self-contained Android application. It does not
communicate with a backend server. Local components provide
presentation, business rules, persistence, security, receipt processing,
notifications, and backup/restore.

### 2.2 Major product capabilities

1.  First-launch profile and security setup.
2.  PIN-protected app access and optional biometric unlock.
3.  Dashboard and financial overview.
4.  Wallet management with per-wallet currency.
5.  Income and expense management.
6.  Category management.
7.  Transaction search, filters, sorting, details, trash, and
    restoration.
8.  Daily, weekly, monthly, yearly, and custom-period reports.
9.  Multiple custom-period budgets.
10. Savings goals and manual contributions.
11. Recurring transaction reminders requiring confirmation.
12. Offline receipt capture, OCR, review, and item extraction.
13. Manual encrypted local backup and restore.
14. Local preferences and reminder settings.

### 2.3 User environment

-   Android phone or tablet supported by the selected minimum SDK.
-   Camera permission is required only for camera capture.
-   Biometric capability depends on device hardware and Android
    biometric enrollment.
-   File access for backup/restore uses Android's Storage Access
    Framework or equivalent user-selected document APIs.
-   No internet permission should be added unless a separately approved,
    justified feature requires it. The current baseline does not require
    network access.

### 2.4 Assumptions

-   The app is primarily used by one person on one device.
-   The preferred default currency is PHP (Philippine Peso), while
    wallets may use different currencies.
-   The app may be installed and used on devices without fingerprint
    hardware.
-   The user can manually export backups and preserve them in a location
    they control.
-   OCR model availability and exact dependency behavior must be
    verified against the chosen bundled ML Kit artifact before
    implementation.

## 3. Functional requirements

Requirement identifiers are stable references for implementation and
testing.

### 3.1 First launch and local profile

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-SET-001              On first launch, the    Must
                          app shall present a     
                          local setup flow before 
                          showing the main        
                          application.            

  FR-SET-002              The setup flow shall    Must
                          allow the user to enter 
                          a full name; this field 
                          is optional.            

  FR-SET-003              The setup flow shall    Must
                          require a preferred     
                          currency, defaulting to 
                          PHP.                    

  FR-SET-004              The setup flow shall    Must
                          allow an optional       
                          monthly income value.   

  FR-SET-005              The setup flow shall    Must
                          require creation and    
                          confirmation of an      
                          app-specific PIN        
                          consisting of 4--6      
                          digits, as previously   
                          proposed.               

  FR-SET-006              The setup flow shall    Should
                          offer optional          
                          biometric unlock when   
                          supported by the        
                          device.                 

  FR-SET-007              The app shall not       Must
                          request email, phone    
                          number, cloud account,  
                          or registration         
                          credentials.            

  FR-SET-008              The user shall be able  Must
                          to change the app PIN   
                          after successful        
                          authentication.         

  FR-SET-009              The application shall   Must
                          persist setup           
                          completion locally.     
  -----------------------------------------------------------------------

**Open decision:** The exact forgotten-PIN recovery behavior is not
finalized. Do not implement a recovery bypass that exposes encrypted
data. Document the consequences of a forgotten PIN and the relationship
between PIN reset, database key recovery, and backup restore before
finalizing this flow.

### 3.2 Authentication and automatic locking

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-AUTH-001             The app shall require   Must
                          the app-specific PIN    
                          before granting access  
                          after a cold start,     
                          unless a valid          
                          supported biometric     
                          unlock flow is used.    

  FR-AUTH-002             The app shall support   Should
                          optional                
                          fingerprint/biometric   
                          unlock using AndroidX   
                          Biometric /             
                          BiometricPrompt.        

  FR-AUTH-003             Biometric failure or    Must
                          cancellation shall      
                          leave PIN               
                          authentication          
                          available.              

  FR-AUTH-004             The app shall           Must
                          automatically lock      
                          after one minute of     
                          user inactivity.        

  FR-AUTH-005             The app shall lock      Must
                          whenever it enters the  
                          background.             

  FR-AUTH-006             The app shall never     Must
                          store the PIN as        
                          plaintext.              

  FR-AUTH-007             The app shall not       Must
                          collect, store, or      
                          process raw fingerprint 
                          data. Biometric         
                          verification shall be   
                          delegated to Android    
                          APIs.                   

  FR-AUTH-008             PIN verification shall  Must
                          use a vetted            
                          password/PIN hashing or 
                          key-derivation approach 
                          with a unique salt and  
                          appropriate work        
                          factor; do not invent   
                          cryptographic           
                          primitives.             

  FR-AUTH-009             Repeated incorrect PIN  Should
                          attempts shall be       
                          handled with a          
                          documented              
                          rate-limiting or delay  
                          policy.                 
  -----------------------------------------------------------------------

**Open decision:** Confirm whether the 4--6 digit PIN length is final
and define the retry/lockout policy. The system must not permanently
destroy user data after a small number of incorrect attempts.

### 3.3 Dashboard

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-DASH-001             The dashboard shall     Must
                          show financial overview 
                          information derived     
                          from local records.     

  FR-DASH-002             The dashboard shall     Must
                          show total income and   
                          expenses for a clearly  
                          identified reporting    
                          period.                 

  FR-DASH-003             The dashboard shall     Must
                          show wallet balances    
                          with currency context.  

  FR-DASH-004             The dashboard shall     Must
                          show recent             
                          transactions.           

  FR-DASH-005             The dashboard shall     Should
                          show budget progress    
                          and savings goal        
                          progress where data     
                          exists.                 

  FR-DASH-006             The dashboard shall     Must
                          provide access to       
                          transaction creation    
                          and major application   
                          areas.                  

  FR-DASH-007             The dashboard shall not Must
                          combine different       
                          currencies into one     
                          total unless a valid    
                          conversion method and   
                          rate are explicitly     
                          available.              
  -----------------------------------------------------------------------

### 3.4 Wallet management

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-WAL-001              The user shall be able  Must
                          to create, view, edit,  
                          archive, and manage     
                          wallets.                

  FR-WAL-002              Each wallet shall have  Must
                          one currency.           

  FR-WAL-003              Wallets shall support   Should
                          common types such as    
                          cash, bank account, and 
                          e-wallet; the type list 
                          may be extensible.      

  FR-WAL-004              Transactions shall      Must
                          reference the wallet in 
                          which the transaction   
                          occurred.               

  FR-WAL-005              Wallet balance shall be Must
                          derived from opening    
                          balance and eligible    
                          transactions, or        
                          maintained through a    
                          rigorously tested       
                          ledger strategy.        

  FR-WAL-006              The app shall prevent   Must
                          deletion of a wallet    
                          that still has          
                          dependent financial     
                          records unless an       
                          explicit safe           
                          reassignment or         
                          archival process is     
                          used.                   
  -----------------------------------------------------------------------

**Open decision:** Define opening balance behavior, wallet archival,
transfer behavior, and whether transfers between different currencies
are supported. Cross-currency transfers must not be guessed or
implemented with an invented exchange rate.

### 3.5 Income and expense transactions

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-TXN-001              The user shall be able  Must
                          to create income and    
                          expense transactions.   

  FR-TXN-002              The user shall be able  Must
                          to edit transaction     
                          details.                

  FR-TXN-003              The user shall be able  Must
                          to view transaction     
                          details and history.    

  FR-TXN-004              The user shall be able  Must
                          to search, filter, and  
                          sort transactions.      

  FR-TXN-005              A transaction shall     Must
                          include amount, type,   
                          date/time, wallet, and  
                          applicable category.    

  FR-TXN-006              A transaction may       Must
                          include a description   
                          and optional receipt    
                          association.            

  FR-TXN-007              Transaction amounts     Proposed
                          shall be positive       
                          values; transaction     
                          type shall determine    
                          whether the amount      
                          increases or decreases  
                          a wallet balance.       

  FR-TXN-008              All financial           Must
                          calculations shall use  
                          integer minor units or  
                          another exact decimal   
                          representation.         

  FR-TXN-009              All date/time handling  Must
                          shall use a documented  
                          local-date and          
                          time-zone strategy.     

  FR-TXN-010              Transaction writes and  Must
                          associated dependent    
                          changes shall be        
                          performed atomically    
                          where required.         
  -----------------------------------------------------------------------

### 3.6 Categories

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-CAT-001              The app shall provide   Must
                          default expense         
                          categories.             

  FR-CAT-002              The user shall be able  Must
                          to create and edit      
                          custom categories.      

  FR-CAT-003              Categories shall        Must
                          identify whether they   
                          apply to income,        
                          expense, or both,       
                          according to the final  
                          category model.         

  FR-CAT-004              Category deletion shall Must
                          not silently orphan or  
                          corrupt historical      
                          transactions.           
  -----------------------------------------------------------------------

Suggested default categories: Food, Transportation, Shopping, Housing,
Utilities, Healthcare, Entertainment, Education, Bills, Travel, Pets,
and Others.

**Open decision:** Confirm default income categories and whether a
category may be shared between income and expense.

### 3.7 Reports and analytics

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-REP-001              The app shall provide   Must
                          daily reports.          

  FR-REP-002              The app shall provide   Must
                          weekly reports.         

  FR-REP-003              The app shall provide   Must
                          monthly reports.        

  FR-REP-004              The app shall provide   Must
                          yearly reports.         

  FR-REP-005              The app shall provide   Must
                          user-defined            
                          custom-period reports.  

  FR-REP-006              The app shall provide   Must
                          category-based expense  
                          breakdowns.             

  FR-REP-007              The app shall provide   Must
                          income-versus-expense   
                          summaries.              

  FR-REP-008              The app shall clearly   Must
                          identify currency and   
                          reporting period for    
                          every monetary total.   

  FR-REP-009              Reports shall be        Must
                          calculated from local   
                          data and remain         
                          available offline.      
  -----------------------------------------------------------------------

Charts may use Vico or another maintained Compose-compatible library.
Exact library version is not yet selected.

### 3.8 Budgets

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-BUD-001              The user shall be able  Must
                          to create multiple      
                          budgets.                

  FR-BUD-002              Each budget shall have  Must
                          a target amount and     
                          explicit start and end  
                          dates.                  

  FR-BUD-003              A budget may be         Must
                          associated with a       
                          category.               

  FR-BUD-004              The app shall calculate Must
                          budget usage from       
                          eligible expense        
                          transactions within the 
                          budget period.          

  FR-BUD-005              The app shall display   Must
                          remaining budget and    
                          progress.               

  FR-BUD-006              The app shall support   Should
                          local budget warning    
                          notifications.          

  FR-BUD-007              Budget calculations     Must
                          shall respect wallet    
                          currency and shall not  
                          aggregate incompatible  
                          currencies.             
  -----------------------------------------------------------------------

**Open decision:** Define whether overlapping budgets are allowed,
whether wallet-scoped budgets are required, and the default warning
threshold. An 80% warning was previously mentioned as an example, not a
confirmed fixed threshold.

### 3.9 Savings goals and contributions

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-SAV-001              The user shall be able  Must
                          to create, edit,        
                          archive, and view       
                          savings goals.          

  FR-SAV-002              Each goal shall have a  Must
                          target amount and       
                          currency.               

  FR-SAV-003              The user shall be able  Must
                          to add manual           
                          contributions to a      
                          goal.                   

  FR-SAV-004              The app shall preserve  Must
                          contribution history.   

  FR-SAV-005              The app shall calculate Must
                          and display goal        
                          progress.               

  FR-SAV-006              Savings contributions   Must
                          shall not silently      
                          create or duplicate     
                          wallet expenses.        
  -----------------------------------------------------------------------

**Open decision:** Determine whether contributions are only tracking
entries or should also be linked to wallet transactions. Do not deduct
wallet balances unless this behavior is explicitly approved.

### 3.10 Recurring transactions and reminders

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-REC-001              The user shall be able  Must
                          to define recurring     
                          income or expense       
                          schedules.              

  FR-REC-002              A schedule shall define Must
                          amount, transaction     
                          type, recurrence rule,  
                          next due date, and      
                          relevant                
                          wallet/category.        

  FR-REC-003              The app shall create or Must
                          identify due            
                          occurrences locally.    

  FR-REC-004              The app shall remind    Must
                          the user about an       
                          upcoming occurrence.    

  FR-REC-005              The app shall require   Must
                          explicit user           
                          confirmation before     
                          creating the actual     
                          financial transaction.  

  FR-REC-006              Skipping, dismissing,   Must
                          or postponing an        
                          occurrence shall not    
                          create a transaction.   

  FR-REC-007              Local reminders shall   Must
                          work without a server   
                          or internet connection, 
                          subject to Android      
                          notification            
                          permissions and         
                          scheduling limits.      
  -----------------------------------------------------------------------

WorkManager may be used for durable local scheduling, but its timing is
subject to Android background execution behavior. Exact alarm APIs
should not be introduced without a justified requirement and
platform-policy review.

### 3.11 Receipt scanning and item extraction

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-RCP-001              The user shall be able  Must
                          to capture a receipt    
                          using CameraX.          

  FR-RCP-002              The receipt recognition Must
                          flow shall use          
                          on-device OCR with an   
                          offline-capable bundled 
                          ML Kit text recognition 
                          dependency.             

  FR-RCP-003              The OCR/parser shall    Must
                          extract only the        
                          approved receipt data   
                          types: store name,      
                          purchase date, item     
                          name, quantity, unit    
                          price, and total        
                          amount.                 

  FR-RCP-004              OCR text recognition    Must
                          and semantic receipt    
                          parsing shall be        
                          separate                
                          responsibilities.       

  FR-RCP-005              The app shall show an   Must
                          editable review screen  
                          before saving extracted 
                          data.                   

  FR-RCP-006              The user shall be able  Must
                          to correct extracted    
                          values.                 

  FR-RCP-007              The user shall be able  Must
                          to add missing receipt  
                          items.                  

  FR-RCP-008              The user shall be able  Must
                          to remove incorrect     
                          receipt items.          

  FR-RCP-009              One receipt shall be    Must
                          associated with one     
                          financial expense       
                          transaction.            

  FR-RCP-010              One receipt may contain Must
                          multiple receipt item   
                          records.                

  FR-RCP-011              Receipt items shall not Must
                          be counted as           
                          independent wallet      
                          transactions or         
                          additional expenses.    

  FR-RCP-012              Receipt image files     Must
                          shall be stored in      
                          private application     
                          storage; the database   
                          shall store a file      
                          reference, not a large  
                          image blob.             

  FR-RCP-013              Receipt capture, OCR,   Must
                          review, and persistence 
                          shall not require       
                          internet access.        

  FR-RCP-014              The app shall handle    Must
                          OCR uncertainty without 
                          silently treating       
                          uncertain output as     
                          verified.               
  -----------------------------------------------------------------------

Receipt scanning scope is intentionally limited to the six approved data
types. Do not add extraction of tax, subtotal, discount, payment card,
cashier, address, or other fields unless the project owner approves a
scope change.

### 3.12 Transaction trash and restoration

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-TRASH-001            The user shall be able  Must
                          to move a transaction   
                          to trash.               

  FR-TRASH-002            The user shall be able  Must
                          to restore a trashed    
                          transaction.            

  FR-TRASH-003            The app shall           Must
                          distinguish soft        
                          deletion from permanent 
                          deletion.               

  FR-TRASH-004            Associated receipt and  Must
                          receipt-item records    
                          shall remain consistent 
                          during trash and        
                          restore operations.     

  FR-TRASH-005            Permanent deletion      Must
                          shall be explicit and   
                          shall follow the        
                          documented retention    
                          policy.                 
  -----------------------------------------------------------------------

**Open decision:** Define whether trash is transaction-only or also
applies to other record types, and define any automatic purge period. Do
not silently purge records.

### 3.13 Encrypted local backup and restore

  ------------------------------------------------------------------------
  ID                      Requirement              Priority
  ----------------------- ------------------------ -----------------------
  FR-BKP-001              The user shall be able   Must
                          to manually export a     
                          backup file to a         
                          location selected by the 
                          user.                    

  FR-BKP-002              The backup shall be      Must
                          encrypted using          
                          authenticated            
                          encryption.              

  FR-BKP-003              A password-based key     Must
                          derivation function      
                          shall derive or protect  
                          the backup encryption    
                          key.                     

  FR-BKP-004              The backup password      Must
                          shall be separate from   
                          the application PIN.     

  FR-BKP-005              The backup shall include Must
                          wallets, transactions,   
                          categories, budgets,     
                          savings goals,           
                          contributions, recurring 
                          schedules/occurrences,   
                          relevant preferences,    
                          receipt metadata, and    
                          receipt image files.     

  FR-BKP-006              The user shall be able   Must
                          to select and restore a  
                          previously exported      
                          backup.                  

  FR-BKP-007              The app shall validate   Must
                          backup format,           
                          integrity, and password  
                          before importing data.   

  FR-BKP-008              The app shall warn the   Must
                          user before replacing or 
                          merging existing local   
                          records.                 

  FR-BKP-009              Restore shall be atomic: Must
                          a failure must not leave 
                          a partially restored     
                          database.                

  FR-BKP-010              Backup and restore shall Must
                          work without cloud       
                          storage or internet      
                          access.                  

  FR-BKP-011              Backup files shall be    Must
                          handled through          
                          user-selected local      
                          storage locations.       

  FR-BKP-012              The app shall provide a  Should
                          local reminder option    
                          encouraging periodic     
                          backups.                 
  ------------------------------------------------------------------------

**Open decisions:** Define backup file extension/container format, KDF
parameters, encryption algorithm configuration, restore policy (replace
versus merge), compatibility policy, and behavior when a backup contains
receipt files that cannot be copied. Use established cryptographic
libraries and documented parameters; do not invent cryptography.

### 3.14 Settings and preferences

  -----------------------------------------------------------------------
  ID                      Requirement             Priority
  ----------------------- ----------------------- -----------------------
  FR-SETTINGS-001         The app shall provide   Must
                          settings for local      
                          preferences and         
                          security controls.      

  FR-SETTINGS-002         The app shall allow the Should
                          user to manage          
                          biometric unlock        
                          preference.             

  FR-SETTINGS-003         The app shall allow the Must
                          user to change the PIN  
                          after authentication.   

  FR-SETTINGS-004         The app shall allow     Should
                          local reminder          
                          preferences to be       
                          configured.             

  FR-SETTINGS-005         The app shall provide   Must
                          manual backup and       
                          restore entry points.   
  -----------------------------------------------------------------------

## 4. External interface requirements

### 4.1 User interface

-   Native Android UI implemented with Jetpack Compose and Material 3.
-   Navigation Compose for in-app navigation.
-   Follow the approved design reference described in Part II.
-   UI must present clear loading, empty, validation, success, and error
    states.
-   All financial values must display their currency.
-   Screen readers and accessible touch targets should be considered.

### 4.2 Hardware interfaces

-   Camera access through CameraX.
-   Biometric hardware access through AndroidX Biometric.
-   Local storage through Android app-private storage and Storage Access
    Framework for user-selected backup files.

### 4.3 Software interfaces

  Interface                         Use
  --------------------------------- ----------------------------------------------
  Room                              Local relational persistence
  DataStore                         Local non-financial preferences and settings
  Android Keystore                  Protect cryptographic keys
  AndroidX Biometric                Biometric prompt and authentication
  CameraX                           Receipt capture
  Bundled ML Kit Text Recognition   On-device OCR
  WorkManager                       Local background reminders and eligible work
  Vico or equivalent                Compose-compatible charts

No backend API is defined or required.

## 5. Non-functional requirements

### 5.1 Offline availability

-   NFR-OFF-001: Core functionality shall work without network
    connectivity.
-   NFR-OFF-002: The app shall not block financial writes on network
    access.
-   NFR-OFF-003: OCR shall use an offline-capable bundled model
    dependency.
-   NFR-OFF-004: Reports and calculations shall use local records.

### 5.2 Security and privacy

-   NFR-SEC-001: PINs and backup passwords shall never be stored as
    plaintext.
-   NFR-SEC-002: Database encryption shall be implemented before real
    financial data is stored.
-   NFR-SEC-003: Encryption keys shall be protected using Android
    Keystore where technically appropriate.
-   NFR-SEC-004: Receipt images shall reside in private application
    storage.
-   NFR-SEC-005: Sensitive information shall not be written to logs,
    crash messages, analytics, or debug output.
-   NFR-SEC-006: The application shall request only permissions
    necessary for approved features.
-   NFR-SEC-007: The application shall not transmit financial records to
    a remote service.
-   NFR-SEC-008: Cryptographic algorithms and KDFs shall come from
    maintained, vetted implementations.
-   NFR-SEC-009: Security design shall consider the OWASP Mobile
    Application Security Verification Standard (MASVS) as a review
    reference.

### 5.3 Accuracy and integrity

-   NFR-DATA-001: Currency calculations shall use exact arithmetic.
-   NFR-DATA-002: Database writes involving related records shall be
    transactional.
-   NFR-DATA-003: Database migrations shall preserve existing records.
-   NFR-DATA-004: Receipt item records shall never be double-counted as
    wallet transactions.
-   NFR-DATA-005: Wallet balances and report totals shall be covered by
    automated tests.

### 5.4 Performance and reliability

-   NFR-PERF-001: Database and OCR work shall not block the main UI
    thread.
-   NFR-PERF-002: UI shall expose loading state for operations that take
    noticeable time.
-   NFR-REL-001: The app shall recover gracefully from interrupted
    backup/restore and OCR operations.
-   NFR-REL-002: Backup restoration shall be atomic.
-   NFR-REL-003: Local data shall remain available after ordinary
    application updates when migrations succeed.

### 5.5 Maintainability and testability

-   NFR-MAINT-001: The app shall use MVVM with Clean Architecture
    principles.
-   NFR-MAINT-002: UI, domain logic, and persistence shall be separated.
-   NFR-MAINT-003: Dependency versions shall be centralized in a Gradle
    version catalog.
-   NFR-MAINT-004: README shall document setup, architecture,
    dependencies, and development progress.
-   NFR-MAINT-005: Important business rules shall have unit tests.
-   NFR-MAINT-006: Database behavior shall have integration tests.
-   NFR-MAINT-007: Critical user flows shall have Compose UI tests.

### 5.6 Usability and visual consistency

-   NFR-UX-001: The app shall follow the approved forest-green and
    warm-ivory design direction.
-   NFR-UX-002: Typography, spacing, colors, shapes, and components
    shall be reusable and consistent.
-   NFR-UX-003: Receipt extraction shall always be reviewable and
    editable before persistence.
-   NFR-UX-004: Destructive actions shall be clear and appropriately
    confirmed.

## 6. Acceptance criteria

A release candidate cannot be considered complete until the following
can be demonstrated:

1.  The app launches and completes first-time local setup.
2.  The user can unlock using PIN and, when configured and supported,
    biometric authentication.
3.  The app locks after one minute of inactivity and on background
    transition.
4.  Wallets with different currencies can be created and displayed
    without invalid cross-currency aggregation.
5.  Income and expenses can be created, edited, listed, filtered, and
    moved to trash/restored.
6.  Financial calculations use exact monetary arithmetic.
7.  Budgets support custom periods and calculate eligible expenses
    correctly.
8.  Savings goals accept manual contributions and preserve history.
9.  Recurring reminders require explicit confirmation before transaction
    creation.
10. Receipt scanning works offline and supports the six approved
    extracted fields.
11. One receipt creates one expense transaction, regardless of receipt
    item count.
12. Receipt images are stored outside the database in private storage.
13. Reports work offline for all required periods.
14. Encrypted backup export and restore work without internet.
15. A wrong password or corrupted backup is rejected without changing
    current data.
16. Database migrations preserve existing records.
17. Unit, database, and UI tests pass.
18. README and technical documentation are updated.
19. No cloud account, Firebase, cloud database, or automatic
    synchronization is present.

------------------------------------------------------------------------

# Part II --- System Architecture Document (SAD)

## 7. Architecture overview

### 7.1 Architectural style

Use **MVVM with Clean Architecture principles**, organized into:

1.  Presentation layer.
2.  Domain layer.
3.  Data layer.
4.  Core/shared infrastructure.

Use dependency inversion: presentation depends on domain abstractions;
data implements domain repository interfaces. Compose screens must never
directly access Room DAOs or database instances.

### 7.2 High-level component view

``` mermaid
flowchart TB
    User[User]
    UI[Presentation: Compose Screens]
    VM[ViewModels and Immutable UI State]
    UC[Domain Use Cases]
    RI[Repository Interfaces]
    REPO[Repository Implementations]
    ROOM[Room Database / DAOs]
    DS[DataStore]
    SEC[Security Services]
    OCR[Receipt Capture and OCR Pipeline]
    FILES[Private Receipt File Storage]
    BACKUP[Encrypted Backup / Restore]
    NOTIFY[Local Notifications / WorkManager]

    User --> UI
    UI --> VM
    VM --> UC
    UC --> RI
    RI --> REPO
    REPO --> ROOM
    REPO --> DS
    VM --> SEC
    OCR --> FILES
    OCR --> REPO
    BACKUP --> ROOM
    BACKUP --> FILES
    NOTIFY --> User
    UC --> NOTIFY
```

### 7.3 Dependency rules

-   Presentation may depend on domain.
-   Domain must not depend on Android UI, Room, or concrete data
    implementations.
-   Data implements domain repository interfaces.
-   Core contains reusable infrastructure and utilities; avoid turning
    it into an unstructured dumping ground.
-   DAOs are used only inside the data layer.
-   Room entities are not exposed directly to Compose UI.
-   Map Room entities to domain models and UI state.
-   ViewModels expose immutable StateFlow or equivalent observable
    state.
-   Use Kotlin Coroutines for asynchronous work.

## 8. Proposed source package structure

The package name and application ID are not yet selected.
`com.example.expensetracker` below is a placeholder and must be replaced
after the project owner approves the final package name.

``` text
app/
  src/
    main/
      java/<approved-package>/
        PersonalExpenseTrackerApp.kt
        MainActivity.kt

        core/
          common/
          designsystem/
          security/
          files/
          notifications/
          time/
          money/

        data/
          local/
            database/
            dao/
            entity/
            relation/
            converter/
          datastore/
          repository/
          mapper/

        domain/
          model/
          repository/
          usecase/

        presentation/
          onboarding/
          authentication/
          dashboard/
          wallets/
          transactions/
          categories/
          budgets/
          savings/
          recurring/
          receipts/
          reports/
          trash/
          settings/
          navigation/
```

Test source sets:

``` text
app/src/test/
app/src/androidTest/
```

This is a proposed package organization, not a claim that these files
already exist. The coding agent may refine folder names while preserving
layer boundaries and feature separation.

## 9. Technology decisions

  Concern                       Selected technology / direction                 Status
  ----------------------------- ----------------------------------------------- ---------------------
  IDE                           Android Studio                                  Confirmed
  Language                      Kotlin                                          Confirmed
  UI                            Jetpack Compose                                 Confirmed
  UI components                 Material 3                                      Confirmed
  Architecture                  MVVM + Clean Architecture principles            Confirmed
  Navigation                    Navigation Compose                              Required stack
  Persistence                   Room / SQLite                                   Confirmed
  Async                         Kotlin Coroutines                               Required stack
  Reactive state                Flow / StateFlow                                Required stack
  Dependency injection          Hilt                                            Required stack
  Preferences                   DataStore                                       Required stack
  Camera                        CameraX                                         Confirmed
  OCR                           Bundled Google ML Kit Text Recognition          Confirmed direction
  Charts                        Vico or equivalent Compose-compatible library   Candidate
  Biometric                     AndroidX Biometric                              Confirmed direction
  Key protection                Android Keystore                                Confirmed
  Local background scheduling   WorkManager                                     Required stack
  Testing                       JUnit, MockK, Compose UI Testing                Required stack
  Build                         Gradle Kotlin DSL                               Confirmed
  Dependency versions           Gradle version catalog                          Required
  Version control               Git + GitHub                                    Confirmed

**Implementation rule:** Verify current stable compatible versions,
Android minimum SDK compatibility, Room/SQLCipher integration support,
ML Kit bundled model artifact behavior, and Kotlin/Compose compiler
compatibility before adding dependencies. Do not invent version numbers
in this specification.

## 10. Feature component design

### 10.1 Presentation components

Each feature should normally contain: - Compose screen(s). - Reusable
feature components. - ViewModel. - Immutable UI state model. - UI
events/actions. - Navigation destination definition where applicable.

Screens should render state and forward user actions. They must not
contain persistence logic or complex financial calculations.

### 10.2 Domain components

Use cases should represent meaningful business actions, for example:

-   CreateTransaction
-   UpdateTransaction
-   MoveTransactionToTrash
-   RestoreTransaction
-   ObserveWalletBalances
-   CalculateDashboardSummary
-   CalculateBudgetProgress
-   CreateSavingsContribution
-   ConfirmRecurringOccurrence
-   SaveReviewedReceipt
-   GenerateReport
-   ExportEncryptedBackup
-   RestoreEncryptedBackup

These are proposed use-case names, not existing functions. Combine or
split them according to cohesive domain responsibilities.

### 10.3 Data components

Repositories coordinate: - Room DAO access. - Entity/domain mapping. -
Transactions across related tables. - File references where required. -
DataStore preferences. - Database transaction boundaries.

Room remains the source of truth for financial records. DataStore is
appropriate for non-relational preferences and small settings, not for
storing the primary financial ledger.

## 11. Core workflows

### 11.1 App startup and unlock

``` mermaid
flowchart TD
    A[Launch app] --> B{First launch?}
    B -- Yes --> C[Local onboarding]
    C --> D[Set preferred currency and optional profile fields]
    D --> E[Create and confirm PIN]
    E --> F[Initialize secure local storage]
    F --> G[Open dashboard]
    B -- No --> H{Biometric enabled and available?}
    H -- Yes --> I[Offer biometric authentication]
    I --> J{Success?}
    J -- Yes --> G
    J -- No --> K[PIN entry]
    H -- No --> K
    K --> L{PIN valid?}
    L -- Yes --> G
    L -- No --> K
```

The exact order of database encryption initialization and PIN setup must
be designed as one security flow. Do not create an unencrypted database
and later assume it can be safely upgraded without a migration plan.

### 11.2 Transaction creation

1.  User selects income or expense.
2.  UI loads available wallets and applicable categories.
3.  User enters amount, date/time, description, and other applicable
    fields.
4.  ViewModel validates basic form state.
5.  Domain use case validates business rules.
6.  Repository writes transaction atomically to Room.
7.  Room Flow emits updated data.
8.  Dashboard, wallet balance, reports, and budget progress update from
    the local source of truth.

### 11.3 Receipt scanning

``` mermaid
flowchart TD
    A[Open receipt scanner] --> B[Capture image with CameraX]
    B --> C[Store temporary image privately]
    C --> D[Run bundled on-device ML Kit OCR]
    D --> E[Parse OCR text into approved fields]
    E --> F[Build editable receipt review]
    F --> G{User confirms?}
    G -- No --> H[Edit fields, add/remove items]
    H --> F
    G -- Yes --> I[Validate receipt and transaction amount]
    I --> J[Create one expense transaction]
    J --> K[Create one receipt record]
    K --> L[Create receipt item records]
    L --> M[Move image to managed private storage]
    M --> N[Commit related records atomically]
```

The implementation must ensure that receipt item records are descriptive
details only. The expense transaction is the only wallet-impacting
record for the receipt.

### 11.4 Recurring occurrence confirmation

1.  A local scheduler identifies an upcoming occurrence.
2.  A local notification or in-app reminder is presented.
3.  User opens the occurrence.
4.  User confirms, skips, or postpones it.
5.  Only confirmation creates the actual transaction.
6.  Occurrence state and transaction creation are committed atomically.

### 11.5 Backup and restore

Export: 1. User chooses Export Backup. 2. User selects a destination
through Android's document picker. 3. User enters and confirms a backup
password. 4. App creates a consistent database snapshot/export. 5.
Receipt image files referenced by the backup are collected. 6. A
manifest and version metadata are created. 7. Backup payload is
encrypted with authenticated encryption using a key derived through a
vetted password-based KDF. 8. Encrypted file is written to the selected
destination. 9. Temporary plaintext staging data is cleaned up.

Restore: 1. User selects a backup file. 2. App validates file format and
metadata. 3. User enters backup password. 4. App derives the key and
authenticates/decrypts the payload. 5. App validates schema version,
required files, relationships, and integrity. 6. App clearly explains
whether restore will replace existing data. 7. App stages the restore
and performs an atomic database replacement/import. 8. Receipt files are
restored to private storage and references are reconciled. 9. On any
failure, existing application data remains intact.

Do not implement a partial restore that leaves database rows pointing to
missing receipt files without reporting and handling the condition.

## 12. Security architecture

### 12.1 Security layers

1.  **App access:** Required PIN and optional Android biometric
    authentication.
2.  **Session/lock control:** Lock after 60 seconds of inactivity and on
    background transition.
3.  **Database at rest:** Evaluate and implement SQLCipher or an
    equivalent Room-compatible encryption approach before real data is
    stored.
4.  **Key protection:** Android Keystore protects key-encryption
    material or database key material, subject to the selected database
    encryption integration.
5.  **Receipt files:** App-private storage; encrypt files at rest if
    required by the final security design.
6.  **Backup:** Separate backup password, password-based KDF,
    authenticated encryption, integrity validation.
7.  **Operational security:** No sensitive logging, no unnecessary
    permissions, no network transfer of financial data.

### 12.2 Key lifecycle

The design must document: - Key generation. - Key wrapping/protection
using Android Keystore. - Key use and in-memory lifetime. - Behavior
when device lock screen/security changes. - Behavior when app data is
cleared or app is reinstalled. - Backup portability to another device. -
Forgotten PIN recovery. - Key rotation, if supported. - Secure deletion
limitations on flash storage.

A key protected by one device's Android Keystore may not be portable to
another device. Therefore, database encryption keys and portable backup
encryption keys must be treated as separate concerns.

### 12.3 PIN and database key separation

Do not assume the app PIN is itself a strong database encryption key. A
short 4--6 digit PIN has a limited search space. Use a vetted design in
which the PIN verification mechanism and database key protection are
carefully separated, rate-limited, and protected by Android Keystore
where appropriate.

The backup password must not be the app PIN by default and must not be
persisted in plaintext.

### 12.4 Database encryption decision

SQLCipher is the candidate previously discussed. Confirm current
Android/Room compatibility, maintenance status, licensing implications,
build configuration, and migration approach before selecting it. If
another equivalent solution is selected, document why and preserve Room
repository abstractions.

## 13. UI architecture and design system

### 13.1 Approved visual direction

The UI must follow the approved Personal Expense Tracker reference:

-   Deep forest-green background/accent.
-   Warm ivory/off-white panels.
-   Muted green highlights and progress indicators.
-   Dark charcoal text.
-   Thin subtle dividers.
-   Rounded cards and panels.
-   Generous whitespace.
-   Restrained outline icons.
-   Compact bottom navigation.
-   Elegant serif headings paired with clean sans-serif figures and
    supporting labels.

The saved reference image is a design direction, not a requirement to
copy every pixel. Maintain consistent layout, hierarchy, and spacing.

### 13.2 Reusable design system

Create shared definitions for: - Color scheme. - Typography. - Shapes
and corner radii. - Spacing scale. - Elevation. - Icon sizing. - Button
styles. - Text field styles. - Cards and financial summary panels. -
Transaction list items. - Progress indicators. - Dialogs and
confirmation sheets. - Empty/loading/error states.

Lora and Inter were previously mentioned as possible font choices, but
exact font selection remains open. Do not treat those font names as
approved final dependencies.

### 13.3 Navigation

A proposed primary navigation structure is: - Dashboard. -
Transactions. - Analytics/Reports. - Budgets. - Settings.

Wallets, savings goals, recurring schedules, receipt scanner, trash, and
other screens may be reached through appropriate feature navigation and
actions. Final navigation placement should be designed consistently with
the approved visual reference.

## 14. Background work and notifications

WorkManager is intended for local background work only, including
eligible reminder scheduling and periodic local backup reminders.

-   No sync worker is required.
-   No network constraint is required.
-   WorkManager does not guarantee exact execution at an exact
    wall-clock time.
-   Respect notification permission requirements on applicable Android
    versions.
-   Avoid excessive background polling.
-   Recalculate and reschedule local work after device reboot or
    schedule changes as needed.

## 15. Testing architecture

### 15.1 Unit tests

At minimum test: - Money parsing and formatting. - Addition/subtraction
and rounding rules. - Wallet balance calculations. - Category and date
filters. - Budget period boundaries. - Budget progress calculations. -
Savings contribution totals. - Recurring schedule generation. - Receipt
item validation. - Receipt-to-expense one-to-one association rules. -
PIN validation and lock timer logic. - Backup metadata and validation
logic.

### 15.2 Database tests

Test: - DAO insert/update/query/delete behavior. - Foreign key
constraints. - Index-backed queries where relevant. - Room migrations
from every released schema version. - Transactional receipt
persistence. - Trash/restore behavior. - Backup export/import
consistency. - Rollback on restore failure. - Referential integrity
after restore.

### 15.3 Compose UI tests

Test: - First-launch setup. - PIN unlock and error states. - Dashboard
rendering. - Add/edit transaction. - Wallet selection. - Budget
creation. - Savings contribution. - Receipt review editing. - Recurring
occurrence confirmation. - Trash restoration. - Backup/restore
confirmation screens.

### 15.4 Device/instrumentation tests

Test on at least: - An emulator. - A physical Android device where
available. - A device with biometric capability and one without, if
possible. - Offline mode. - Camera permission denied/granted. -
Notification permission denied/granted. - Low-storage and interrupted
backup conditions where practical.

## 16. Build, release, and Git workflow

### 16.1 Build system

-   Gradle Kotlin DSL.
-   Centralized dependency versions using `gradle/libs.versions.toml`.
-   Use compatible stable versions verified at implementation time.
-   Keep secrets and signing credentials out of Git.

### 16.2 GitHub workflow --- Hybrid

The project owner selected this workflow:

  -----------------------------------------------------------------------
  Branch                  Purpose                 Rule
  ----------------------- ----------------------- -----------------------
  `main`                  Stable tested           No unfinished or
                          application             untested work

  `develop`               Active development      Small fixes may be
                                                  committed directly

  `feature/*`             Major features          Use Pull Requests
                                                  targeting `develop`
  -----------------------------------------------------------------------

Examples: - Small spacing or typo fix: commit directly to `develop`. -
Major receipt scanner or backup feature: feature branch, test, Pull
Request to `develop`. - Release: test `develop`, then merge into `main`.

Use descriptive commit messages, for example: -
`feat: add expense transaction screen` -
`fix: correct expense total calculation` -
`ui: improve dashboard layout` - `db: add receipt entity` -
`test: add transaction repository tests` - `docs: update project README`

Merging a Pull Request does not update an installed APK automatically.
To update an installed application while preserving local data, preserve
application ID and signing continuity, increment version code
appropriately, and provide safe Room migrations.

## 17. Implementation process constraints for the coding agent

The coding agent must follow these rules:

1.  Do not generate the entire application in one response or one
    code-generation step.
2.  Work in small, reviewable phases.
3.  Before each phase, list files to create or modify and explain their
    responsibilities.
4.  Inspect the actual repository before making assumptions about
    existing files.
5.  Do not overwrite existing work without explaining the change.
6.  Use the approved architecture and requirements.
7.  Build after each meaningful implementation phase.
8.  Fix compilation errors before moving to the next phase.
9.  Add tests for business logic and data operations.
10. Do not claim a feature is complete unless its implementation and
    tests have been verified.
11. Update README and progress documentation.
12. Record unresolved questions instead of making silent product
    decisions.
13. Do not introduce cloud services or unapproved features.
14. Prefer complete, coherent file changes over disconnected snippets.
15. Explain commands and Android Studio actions in beginner-friendly
    steps.

------------------------------------------------------------------------

# Part III --- Database Design Document (DBD)

## 18. Database overview

### 18.1 Database technology

-   Room persistence library.
-   SQLite storage engine.
-   Room DAOs for data access.
-   Room entities and relations.
-   Room migrations for schema changes.
-   DataStore for non-relational preferences.
-   SQLCipher or an equivalent encryption integration is to be evaluated
    and selected before real data storage.

### 18.2 Source of truth

Room is the source of truth for financial records. UI state is derived
from repository flows backed by Room. Do not maintain competing copies
of financial balances in unrelated preference storage.

### 18.3 Naming conventions

Proposed conventions: - Table names: singular or plural consistently;
this document uses singular PascalCase labels for readability. - Kotlin
entity classes: singular PascalCase, e.g. `WalletEntity`. - Column
names: `snake_case`. - Primary key: `id`. - Foreign keys:
`<referenced_entity>_id`. - Timestamps: UTC epoch milliseconds or a
documented equivalent. - Calendar dates: ISO `YYYY-MM-DD` or a
type-converted `LocalDate`, with explicit conversion strategy. -
Currency: ISO 4217 currency code (e.g. `PHP`).

The final implementation must use one consistent date/time strategy.

## 19. Money and currency representation

### 19.1 No floating-point money

Do not use `Float` or `Double` for stored or calculated money.

**Recommended proposed representation:** Store monetary values as signed
64-bit integer minor units (`Long`) together with an ISO currency code.

Example: - PHP 125.50 → `12550` minor units. - Currency code → `PHP`.

This assumes two decimal minor units for PHP. The implementation must
use currency metadata rather than assuming every currency has exactly
two decimal places.

### 19.2 Currency rules

-   Every wallet has exactly one currency.
-   Every wallet transaction uses the currency of its wallet.
-   Budget and savings goal currency must be explicit or unambiguously
    derived from a single wallet.
-   Do not sum unlike currencies.
-   Do not invent exchange rates.
-   Cross-currency transfers remain an open decision.

### 19.3 Amount validation

-   Reject zero or negative user-entered transaction amounts unless a
    specific domain operation requires a signed adjustment.
-   Prefer positive amount plus transaction type to determine direction.
-   Validate maximum values and overflow.
-   Use exact conversion/formatting rules for display.

## 20. Conceptual entity relationship diagram

The following is a proposed logical model. Exact optionality and
transfer behavior require confirmation where noted.

``` mermaid
erDiagram
    Wallet ||--o{ Transaction : contains
    Category o|--o{ Transaction : classifies
    Transaction ||--o| Receipt : has
    Receipt ||--o{ ReceiptItem : contains
    Category o|--o{ Budget : scopes
    Wallet o|--o{ Budget : scopes
    SavingsGoal ||--o{ SavingsContribution : receives
    Wallet o|--o{ SavingsContribution : source_wallet
    RecurringSchedule ||--o{ RecurringOccurrence : generates
    Wallet ||--o{ RecurringSchedule : uses
    Category o|--o{ RecurringSchedule : classifies

    Wallet {
      long id PK
      string name
      string type
      string currency_code
      long opening_balance_minor
      boolean is_archived
    }
    Category {
      long id PK
      string name
      string transaction_type
      boolean is_default
      boolean is_archived
    }
    Transaction {
      long id PK
      long wallet_id FK
      long category_id FK
      string type
      long amount_minor
      string currency_code
      long occurred_at
      string description
      boolean is_trashed
    }
    Receipt {
      long id PK
      long transaction_id FK
      string store_name
      string purchase_date
      string image_relative_path
    }
    ReceiptItem {
      long id PK
      long receipt_id FK
      string item_name
      string quantity
      long unit_price_minor
    }
    Budget {
      long id PK
      long category_id FK
      long wallet_id FK
      long amount_limit_minor
      string currency_code
      string start_date
      string end_date
    }
    SavingsGoal {
      long id PK
      string name
      long target_amount_minor
      string currency_code
    }
    SavingsContribution {
      long id PK
      long goal_id FK
      long source_wallet_id FK
      long amount_minor
      long contributed_at
    }
    RecurringSchedule {
      long id PK
      long wallet_id FK
      long category_id FK
      string type
      long amount_minor
      string recurrence_rule
    }
    RecurringOccurrence {
      long id PK
      long schedule_id FK
      long due_at
      string status
      long transaction_id FK
    }
```

## 21. Proposed table specifications

The definitions below are a logical baseline, not generated Room code.
Use Room-supported types and explicit `@TypeConverter`s where needed.

### 21.1 `Wallet`

Purpose: Stores each cash, bank, or e-wallet container.

  Column                    Proposed type   Constraints / notes
  ------------------------- --------------- ---------------------------------------------------
  `id`                      INTEGER         Primary key; auto-generated or stable ID strategy
  `name`                    TEXT            Required
  `type`                    TEXT            Required; e.g. CASH, BANK, EWALLET, OTHER
  `currency_code`           TEXT            Required ISO 4217 code
  `opening_balance_minor`   INTEGER         Required exact integer amount
  `description`             TEXT            Optional
  `is_archived`             INTEGER         Required boolean
  `created_at`              INTEGER         Required timestamp
  `updated_at`              INTEGER         Required timestamp

Indexes: - Index `currency_code`. - Index `is_archived`.

Rules: - Do not delete a wallet with dependent transactions without a
defined safe process. - Balance calculation must account for opening
balance and non-trashed transactions using consistent rules. - Do not
aggregate wallet balances across currencies without an approved
conversion feature.

### 21.2 `Category`

Purpose: Classifies income and expense transactions.

  -----------------------------------------------------------------------
  Column                  Proposed type           Constraints / notes
  ----------------------- ----------------------- -----------------------
  `id`                    INTEGER                 Primary key

  `name`                  TEXT                    Required

  `transaction_type`      TEXT                    Required; EXPENSE,
                                                  INCOME, or approved
                                                  BOTH model

  `icon_key`              TEXT                    Optional stable icon
                                                  identifier

  `color_key`             TEXT                    Optional design token

  `is_default`            INTEGER                 Required boolean

  `is_archived`           INTEGER                 Required boolean

  `created_at`            INTEGER                 Required timestamp

  `updated_at`            INTEGER                 Required timestamp
  -----------------------------------------------------------------------

Indexes: - Index `transaction_type`. - Index `is_archived`. - Consider
unique constraint on normalized category name plus type if duplicates
are prohibited.

Rules: - Seed default categories in a controlled database
initialization/migration step. - Do not cascade-delete historical
transactions when a category is removed. - Prefer archive or
reassignment for categories already referenced by records.

### 21.3 `Transaction`

Purpose: Stores income and expense financial events.

  -----------------------------------------------------------------------
  Column                  Proposed type           Constraints / notes
  ----------------------- ----------------------- -----------------------
  `id`                    INTEGER                 Primary key

  `wallet_id`             INTEGER                 Required FK to Wallet

  `category_id`           INTEGER                 Nullable only if the
                                                  final category rules
                                                  allow uncategorized
                                                  transactions

  `type`                  TEXT                    Required; INCOME or
                                                  EXPENSE in baseline

  `amount_minor`          INTEGER                 Required positive
                                                  integer

  `currency_code`         TEXT                    Required; must match
                                                  wallet currency

  `description`           TEXT                    Optional

  `occurred_at`           INTEGER                 Required timestamp

  `created_at`            INTEGER                 Required timestamp

  `updated_at`            INTEGER                 Required timestamp

  `is_trashed`            INTEGER                 Required boolean

  `trashed_at`            INTEGER                 Nullable

  `notes`                 TEXT                    Optional if approved
  -----------------------------------------------------------------------

Indexes: - Index `wallet_id`. - Index `category_id`. - Index
`occurred_at`. - Composite index `(wallet_id, occurred_at)`. - Composite
index `(type, occurred_at)`. - Index `is_trashed`.

Foreign keys: - `wallet_id` → Wallet. - `category_id` → Category.

Rules: - Store positive amount plus direction in `type`. - A
transaction's currency must match its wallet's currency. - Trashed
transactions must be excluded from active balance, budget, and report
calculations unless a specific trash view is being rendered. - A
transaction associated with a receipt is the only wallet-impacting
expense for that receipt. - Use a Room transaction for changes that also
modify receipt/recurrence records.

**Open decision:** Whether transaction IDs use auto-incrementing local
integers or UUIDs. Since there is no synchronization, local integer
primary keys are acceptable, but stable UUIDs may simplify portable
backup references. Select one strategy and use it consistently.

### 21.4 `Budget`

Purpose: Stores multiple budgets with explicit custom date periods.

  Column                 Proposed type   Constraints / notes
  ---------------------- --------------- --------------------------------------------
  `id`                   INTEGER         Primary key
  `name`                 TEXT            Required
  `category_id`          INTEGER         Nullable for an overall budget
  `wallet_id`            INTEGER         Nullable if not wallet-scoped
  `amount_limit_minor`   INTEGER         Required positive integer
  `currency_code`        TEXT            Required
  `start_date`           TEXT            Required ISO local date
  `end_date`             TEXT            Required ISO local date; must be \>= start
  `is_archived`          INTEGER         Required boolean
  `created_at`           INTEGER         Required timestamp
  `updated_at`           INTEGER         Required timestamp

Indexes: - Index `category_id`. - Index `wallet_id`. - Composite index
`(start_date, end_date)`. - Index `is_archived`.

Rules: - Budget spending is calculated from eligible expense
transactions in the budget period. - Currency must match the relevant
wallet or explicit budget currency. - Define overlap and scope semantics
before implementation. - Date range boundaries must be consistent and
tested.

### 21.5 `SavingsGoal`

Purpose: Stores a user's savings target.

  Column                  Proposed type   Constraints / notes
  ----------------------- --------------- -----------------------------------
  `id`                    INTEGER         Primary key
  `name`                  TEXT            Required
  `description`           TEXT            Optional
  `target_amount_minor`   INTEGER         Required positive integer
  `currency_code`         TEXT            Required
  `target_date`           TEXT            Optional ISO local date
  `is_completed`          INTEGER         Required boolean or derived state
  `is_archived`           INTEGER         Required boolean
  `created_at`            INTEGER         Required timestamp
  `updated_at`            INTEGER         Required timestamp

Indexes: - Index `is_archived`. - Index `target_date`.

Rules: - Current saved amount should normally be derived from
contributions rather than independently updated in two places. -
Completion status may be derived from contribution total and target
amount; if persisted, keep it consistent.

### 21.6 `SavingsContribution`

Purpose: Stores manual contributions to a savings goal.

  -----------------------------------------------------------------------
  Column                  Proposed type           Constraints / notes
  ----------------------- ----------------------- -----------------------
  `id`                    INTEGER                 Primary key

  `goal_id`               INTEGER                 Required FK to
                                                  SavingsGoal

  `source_wallet_id`      INTEGER                 Nullable until
                                                  wallet-linking behavior
                                                  is approved

  `amount_minor`          INTEGER                 Required positive
                                                  integer

  `currency_code`         TEXT                    Required

  `contributed_at`        INTEGER                 Required timestamp

  `note`                  TEXT                    Optional

  `created_at`            INTEGER                 Required timestamp
  -----------------------------------------------------------------------

Indexes: - Index `goal_id`. - Index `contributed_at`. - Index
`source_wallet_id`.

Rules: - Contributions are manual tracking records. - Do not
automatically deduct from wallet balance unless wallet-linked
contribution behavior is explicitly approved. - Contribution currency
must match the goal currency unless a conversion feature is explicitly
designed.

### 21.7 `RecurringSchedule`

Purpose: Defines a repeating expected income or expense.

  -----------------------------------------------------------------------
  Column                  Proposed type           Constraints / notes
  ----------------------- ----------------------- -----------------------
  `id`                    INTEGER                 Primary key

  `name`                  TEXT                    Required

  `type`                  TEXT                    Required; INCOME or
                                                  EXPENSE

  `wallet_id`             INTEGER                 Required FK

  `category_id`           INTEGER                 Nullable according to
                                                  category rules

  `amount_minor`          INTEGER                 Required positive
                                                  integer

  `currency_code`         TEXT                    Required

  `recurrence_rule`       TEXT                    Required structured
                                                  rule; format to be
                                                  selected

  `start_date`            TEXT                    Required ISO local date

  `next_due_at`           INTEGER                 Required timestamp/date
                                                  representation

  `end_date`              TEXT                    Optional

  `is_enabled`            INTEGER                 Required boolean

  `created_at`            INTEGER                 Required timestamp

  `updated_at`            INTEGER                 Required timestamp
  -----------------------------------------------------------------------

Indexes: - Index `wallet_id`. - Index `next_due_at`. - Index
`is_enabled`.

Rules: - A schedule does not itself change a wallet balance. - A
confirmed occurrence creates a transaction. - Recurrence rule format and
month-end behavior must be explicitly defined.

### 21.8 `RecurringOccurrence`

Purpose: Represents one due instance of a recurring schedule and records
the user's decision.

  -----------------------------------------------------------------------
  Column                  Proposed type           Constraints / notes
  ----------------------- ----------------------- -----------------------
  `id`                    INTEGER                 Primary key

  `schedule_id`           INTEGER                 Required FK

  `due_at`                INTEGER                 Required

  `status`                TEXT                    PENDING, CONFIRMED,
                                                  SKIPPED, POSTPONED, or
                                                  other approved states

  `transaction_id`        INTEGER                 Nullable FK to
                                                  Transaction; populated
                                                  after confirmation

  `confirmed_at`          INTEGER                 Nullable

  `created_at`            INTEGER                 Required timestamp

  `updated_at`            INTEGER                 Required timestamp
  -----------------------------------------------------------------------

Indexes: - Composite unique index `(schedule_id, due_at)` to prevent
duplicate occurrences. - Index `status`. - Index `due_at`.

Rules: - Confirmation and transaction creation must be atomic. - A
pending or skipped occurrence must not affect balances. - Do not create
duplicate transactions if a confirmation action is retried.

### 21.9 `Receipt`

Purpose: Stores receipt metadata linked to one expense transaction.

  -----------------------------------------------------------------------
  Column                  Proposed type           Constraints / notes
  ----------------------- ----------------------- -----------------------
  `id`                    INTEGER                 Primary key

  `transaction_id`        INTEGER                 Required unique FK to
                                                  Transaction

  `store_name`            TEXT                    Optional if OCR cannot
                                                  identify it

  `purchase_date`         TEXT                    Optional ISO local date
                                                  if unavailable

  `total_amount_minor`    INTEGER                 Required once receipt
                                                  is confirmed

  `currency_code`         TEXT                    Required

  `image_relative_path`   TEXT                    Private app-storage
                                                  relative path; nullable
                                                  only if image retention
                                                  is optional

  `created_at`            INTEGER                 Required timestamp

  `updated_at`            INTEGER                 Required timestamp
  -----------------------------------------------------------------------

Indexes and constraints: - Unique index on `transaction_id` to enforce
one receipt per transaction. - Foreign key to Transaction. - Define
deletion behavior carefully; do not accidentally remove the transaction
when a receipt is removed.

Rules: - The receipt is associated with exactly one expense
transaction. - Receipt total should agree with the linked transaction
amount after user review, subject to an explicitly documented
tolerance/rounding policy. - Do not store the receipt image as a BLOB. -
Do not add unapproved receipt fields.

### 21.10 `ReceiptItem`

Purpose: Stores one item extracted from or entered for a receipt.

  -----------------------------------------------------------------------
  Column                  Proposed type           Constraints / notes
  ----------------------- ----------------------- -----------------------
  `id`                    INTEGER                 Primary key

  `receipt_id`            INTEGER                 Required FK to Receipt

  `item_name`             TEXT                    Required

  `quantity`              TEXT or exact decimal   Required; final
                          representation          representation to be
                                                  selected

  `unit_price_minor`      INTEGER                 Required

  `created_at`            INTEGER                 Required timestamp

  `updated_at`            INTEGER                 Required timestamp
  -----------------------------------------------------------------------

Indexes: - Index `receipt_id`.

Rules: - Receipt item records are descriptive children of a receipt. -
They must not create wallet transactions. - If quantity can be
fractional, define a precise decimal representation. Do not use
Float/Double. - A line total may be calculated from quantity and unit
price, but rounding rules must be defined and tested. - The receipt's
expense transaction is the only wallet-impacting record.

### 21.11 Local profile and preferences

The app requires a small local profile/preferences model. Profile
information may be stored in DataStore or a dedicated local table
depending on whether it needs relational queries.

Potential fields: - Setup completion. - Optional full name. - Preferred
currency. - Optional monthly income in exact minor units. - Biometric
enabled preference. - Notification preferences. - Reminder
preferences. - UI preferences if later approved.

Do not store PIN plaintext, backup passwords, or raw encryption keys in
DataStore.

### 21.12 Security metadata

Security metadata may be stored using a carefully reviewed secure
storage design. It may include: - PIN salt and verifier/hash metadata. -
Key-wrapping metadata or key alias references. - Security configuration
version. - Failed-attempt counters and lockout state, if appropriate.

Actual key material should be protected by Android Keystore and should
not be stored as ordinary plaintext database fields.

### 21.13 Backup manifest and metadata

The backup format should include a manifest with: - Backup format
version. - Application data schema version. - Creation timestamp. -
Currency metadata needed to interpret stored amounts. - Entity counts or
integrity metadata. - Receipt file manifest and relative paths. -
Cryptographic parameters required for password-based decryption.

Do not include secrets or the app PIN verifier in a way that weakens
local authentication. Final backup contents and security metadata
require a reviewed design.

## 22. Relationships and deletion rules

  --------------------------------------------------------------------------------
  Parent                Child                 Relationship      Proposed rule
  --------------------- --------------------- ----------------- ------------------
  Wallet                Transaction           1-to-many         Restrict physical
                                                                wallet deletion
                                                                while transactions
                                                                exist; archive
                                                                wallet

  Category              Transaction           1-to-many         Restrict or set
                                                                null only if
                                                                category is
                                                                nullable; preserve
                                                                history

  Transaction           Receipt               1-to-0/1          Unique transaction
                                                                FK; define
                                                                explicit receipt
                                                                deletion behavior

  Receipt               ReceiptItem           1-to-many         Cascade delete
                                                                items only when
                                                                receipt is
                                                                permanently
                                                                deleted

  Category              Budget                1-to-many         Preserve budget
                                                                history;
                                                                archive/reassign
                                                                category

  Wallet                Budget                1-to-many         Preserve budget
                                              optional          history

  SavingsGoal           SavingsContribution   1-to-many         Cascade only on
                                                                explicit permanent
                                                                goal deletion,
                                                                subject to
                                                                confirmation

  Wallet                SavingsContribution   1-to-many         Restrict or set
                                              optional          null if wallet is
                                                                archived/deleted

  RecurringSchedule     RecurringOccurrence   1-to-many         Preserve
                                                                historical
                                                                occurrences when
                                                                schedule is
                                                                disabled

  RecurringOccurrence   Transaction           0/1-to-1          Transaction
                                                                created only on
                                                                confirmation
  --------------------------------------------------------------------------------

Prefer archival or soft deletion where historical financial data must
remain understandable. Use database foreign keys and explicit deletion
policies; do not rely only on UI safeguards.

## 23. Database transactions and consistency rules

The following operations must be atomic where applicable:

-   Create expense transaction with receipt and receipt items.
-   Edit a receipt-linked transaction and its receipt total.
-   Confirm recurring occurrence and create its transaction.
-   Move transaction to trash and update related state.
-   Restore transaction and related receipt state.
-   Import/restore backup.
-   Any multi-table operation that could otherwise leave inconsistent
    financial data.

Use Room `@Transaction` or database transaction APIs appropriately.

## 24. Balance, budget, and report calculation rules

### 24.1 Wallet balance

Proposed rule:

`wallet balance = opening balance + eligible income - eligible expenses`

-   Exclude trashed transactions.
-   Include only transactions belonging to that wallet.
-   Use exact minor units.
-   Transfers are not part of the confirmed baseline until their
    semantics are approved.
-   Currency must match wallet currency.

### 24.2 Budget spending

Proposed rule:

-   Include only active expense transactions.
-   Include transactions whose local transaction date falls within the
    budget's inclusive start/end dates.
-   Apply category and wallet filters when present.
-   Exclude trashed transactions.
-   Use exact currency matching.

### 24.3 Savings progress

Proposed rule:

`goal progress = sum(active contributions)`

Do not duplicate a separate mutable current amount unless there is a
compelling performance reason and a tested consistency strategy.

### 24.4 Receipt total

The receipt total is a descriptive total tied to the linked expense
transaction. Receipt item sums may be compared with the total as a
validation aid, but the receipt item rows must not be independently
included in wallet balance or expense reports.

## 25. Indexing and query considerations

Add indexes based on actual query patterns, including: - Transactions by
wallet and date. - Transactions by category and date. - Transactions by
type and date. - Active versus trashed transactions. - Budgets by date
range and scope. - Recurring occurrences by due date/status. - Receipt
items by receipt ID. - Contributions by goal and date.

Do not add excessive indexes without considering write overhead. Verify
important query plans when performance becomes relevant.

## 26. Database migrations

-   Set an explicit Room database version.
-   Every released schema change must have a migration.
-   Do not use destructive migration for production financial data.
-   Test migrations from every prior released version.
-   Back up data before any risky migration if the application provides
    a safe supported mechanism.
-   Validate foreign keys and row counts after migration.
-   Update schema export files and repository documentation.
-   Keep migration tests in version control.

The initial database version and migration classes do not yet exist and
must be created during implementation.

## 27. Data retention and deletion

Open decisions to finalize: - Whether trashed transactions are retained
indefinitely or purged after a defined period. - Whether permanent
transaction deletion also permanently deletes the associated receipt
image. - Whether a receipt can be detached from a transaction. - Whether
archived wallets/categories/goals can be restored. - Whether backup
restore replaces all records or supports merge. - Whether receipt images
are included in every backup by default.

Until these are approved, implement explicit user-driven deletion and
avoid automatic destructive cleanup.

------------------------------------------------------------------------

# Part IV --- Project Execution and Handover

## 28. Confirmed project decisions summary

  -----------------------------------------------------------------------
  Area                                Decision
  ----------------------------------- -----------------------------------
  Product                             Personal Expense Tracker

  Platform                            Native Android

  Language                            Kotlin

  UI                                  Jetpack Compose + Material 3

  Architecture                        MVVM + Clean Architecture
                                      principles

  Navigation                          Navigation Compose

  Local database                      Room / SQLite

  App mode                            Fully offline, single-user,
                                      single-device

  Cloud                               No cloud database or sync

  Accounts                            No sign-in or registration

  App security                        Required app-specific PIN

  Biometrics                          Optional fingerprint/biometric
                                      unlock

  Lock policy                         1 minute inactivity and app
                                      background

  Key protection                      Android Keystore

  Database encryption                 SQLCipher or equivalent to be
                                      evaluated

  Receipt capture                     CameraX

  OCR                                 Bundled on-device ML Kit

  Receipt fields                      Store, date, item, quantity, unit
                                      price, total

  Receipt relationship                One receipt to one expense
                                      transaction; multiple items

  Wallets                             Multiple wallets with individual
                                      currencies

  Default currency                    PHP

  Budgets                             Multiple custom-period budgets

  Savings                             Goals with manual contributions

  Recurring                           Reminders require user confirmation

  Trash                               Transaction restoration required

  Backup                              Manual encrypted local
                                      export/restore

  Backup password                     Separate from app PIN

  Version control                     GitHub Hybrid workflow

  UI direction                        Forest green, warm ivory, muted
                                      green, serif headings
  -----------------------------------------------------------------------

## 29. Development status

At the time this specification was prepared, the project is in the
requirements and planning stage.

Completed in planning: - Product objective and scope. - Offline-only
architecture decision. - Technology direction. - Functional feature
requirements. - Receipt workflow and data rules. - Security direction. -
Backup and restore requirement. - UI visual direction. - Hybrid GitHub
workflow.

Not verified as implemented: - GitHub repository and branches. - Android
Studio project. - Application ID/package name. - Gradle setup and
dependency versions. - Room schema/entities/DAOs. - Compose screens. -
ViewModels/use cases/repositories. - Receipt scanner/parser. - Security
and database encryption. - Backup/restore. - Automated tests. - APK.

## 30. Recommended implementation phases

1.  **Phase 1 --- Environment and repository:** Verify GitHub, Git,
    GitHub Desktop, Android Studio, repository branches, and initial
    project setup.
2.  **Phase 2 --- Architecture foundation:** Confirm package name, SDK
    levels, dependency versions, Hilt setup, navigation skeleton,
    README, and project conventions.
3.  **Phase 3 --- Database/security foundation:** Finalize money/date
    models, Room entities, relationships, migrations, and encryption
    strategy before real data storage.
4.  **Phase 4 --- Design system:** Implement theme, typography, reusable
    Compose components, and navigation.
5.  **Phase 5 --- Core finance:** Wallets, categories, income/expense
    transactions, history, trash/restore, and dashboard.
6.  **Phase 6 --- Budgets and savings:** Custom-period budgets, goal
    tracking, and manual contributions.
7.  **Phase 7 --- Receipt scanner:** CameraX, bundled OCR, parsing,
    review UI, private file storage, and transaction association.
8.  **Phase 8 --- Reports and recurring reminders:** Period reports,
    charts, recurrence rules, local scheduling, and confirmation
    workflow.
9.  **Phase 9 --- Security:** PIN, biometric, lock lifecycle, Keystore,
    database encryption, and secure file handling.
10. **Phase 10 --- Backup and restore:** Encrypted export/import,
    integrity validation, and recovery tests.
11. **Phase 11 --- QA and release:** Unit/integration/UI testing,
    offline/device testing, documentation, signing, and APK preparation.

Security architecture and encrypted storage must be addressed early
enough that real financial records are never first written to an
unprotected production database.

## 31. Immediate instructions to the Android Studio agent

Before writing code:

1.  Inspect the repository and report the actual files, branches, build
    configuration, and current implementation state.
2.  Compare the repository against this specification.
3.  Identify missing decisions that block implementation.
4.  Do not create duplicate project structures if a project already
    exists.
5.  Begin with the earliest incomplete implementation phase.
6.  Before modifying files, provide a short plan listing files to
    create/change and why.
7.  Implement only that phase.
8.  Run the relevant Gradle build and tests.
9.  Report exact build/test results and unresolved issues.
10. Update README and progress notes.

The agent must not: - Add Firebase or cloud synchronization. - Add login
or registration. - Add online OCR or cloud AI. - use floating-point
money. - Allow receipt items to affect wallet balances separately. -
Save receipt images as database blobs. - Store PINs, backup passwords,
or encryption keys as plaintext. - Use destructive Room migrations for
production data. - Claim untested functionality is complete. - Invent
unresolved product decisions.

## 32. Open decision register

These decisions must be resolved during the appropriate design phase:

  -----------------------------------------------------------------------
  ID                      Open decision           Why it matters
  ----------------------- ----------------------- -----------------------
  OD-001                  Final application ID    Android identity,
                          and Kotlin package      build, signing

  OD-002                  Minimum, compile, and   Device compatibility
                          target SDK              and platform behavior

  OD-003                  Exact stable dependency Build reproducibility
                          versions                

  OD-004                  Final currency metadata Correct money
                          and minor-unit handling calculations

  OD-005                  Cross-currency transfer Prevent incorrect
                          support                 balances

  OD-006                  Wallet opening balance  Ledger correctness
                          and archive behavior    

  OD-007                  Income category         Category validation
                          defaults and category   
                          type rules              

  OD-008                  Budget overlap and      Budget calculations
                          wallet-scope semantics  

  OD-009                  Savings contribution    Avoid accidental double
                          relationship to wallets counting

  OD-010                  Recurrence rule format  Correct occurrence
                          and month-end behavior  generation

  OD-011                  Trash retention and     Data retention
                          permanent deletion      
                          policy                  

  OD-012                  Receipt image retention File lifecycle
                          and deletion policy     

  OD-013                  Quantity decimal        Receipt arithmetic
                          precision and receipt   
                          line rounding           

  OD-014                  PIN retry policy and    Security and data
                          forgotten-PIN recovery  recoverability

  OD-015                  SQLCipher or            Data-at-rest protection
                          alternative encryption  
                          integration             

  OD-016                  Database key lifecycle  Prevent unrecoverable
                          and device migration    data

  OD-017                  Backup container format Secure portable backups
                          and cryptographic       
                          parameters              

  OD-018                  Backup restore replace  Data-loss prevention
                          versus merge            

  OD-019                  Final font selection    Design system

  OD-020                  Whether PDF/CSV export  Scope and
                          is in first release     implementation effort
  -----------------------------------------------------------------------

Do not block unrelated work on decisions that are not yet needed. For
each decision, document options, recommendation, trade-offs, and obtain
project-owner approval where behavior changes.

------------------------------------------------------------------------

# End of Specification

**Implementation authority:** This document is the consolidated baseline
for the Personal Expense Tracker. Keep it updated when the project owner
approves changes. The SRS defines required behavior; the SAD defines
architectural boundaries; the DBD defines the proposed persistence
model. Where an item is marked Proposed or Open decision, do not
represent it as an already-approved or implemented fact.
