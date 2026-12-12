package com.kisannexus.communication;

import com.kisannexus.users.User;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "user_preferences")
public class UserPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "date_format", nullable = false, length = 32)
    private String dateFormat = "DD/MM/YYYY";

    @Column(name = "number_format", nullable = false, length = 32)
    private String numberFormat = "en-IN";

    @Column(name = "currency_display", nullable = false, length = 8)
    private String currencyDisplay = "INR";

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone = "Asia/Kolkata";

    @Column(name = "profile_public", nullable = false)
    private boolean profilePublic = true;

    @Column(name = "allow_buyer_messages", nullable = false)
    private boolean allowBuyerMessages = true;

    @Column(name = "high_contrast", nullable = false)
    private boolean highContrast = false;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void onSave() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getDateFormat() { return dateFormat; }
    public void setDateFormat(String dateFormat) { this.dateFormat = dateFormat; }
    public String getNumberFormat() { return numberFormat; }
    public void setNumberFormat(String numberFormat) { this.numberFormat = numberFormat; }
    public String getCurrencyDisplay() { return currencyDisplay; }
    public void setCurrencyDisplay(String currencyDisplay) { this.currencyDisplay = currencyDisplay; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public boolean isProfilePublic() { return profilePublic; }
    public void setProfilePublic(boolean profilePublic) { this.profilePublic = profilePublic; }
    public boolean isAllowBuyerMessages() { return allowBuyerMessages; }
    public void setAllowBuyerMessages(boolean allowBuyerMessages) { this.allowBuyerMessages = allowBuyerMessages; }
    public boolean isHighContrast() { return highContrast; }
    public void setHighContrast(boolean highContrast) { this.highContrast = highContrast; }
    public Instant getUpdatedAt() { return updatedAt; }
}
