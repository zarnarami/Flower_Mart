package address;

import util.Validation;

/**
 * Model representing a customer's saved delivery address.
 */
public class CustomerAddress {

    private final String addressId;
    private final String userEmail;
    private String fullName;
    private String phone;
    private String streetAddress;
    private String landmark;
    private String city;
    private String state;
    private String pincode;
    private String addressType;
    private boolean isDefault;

    public CustomerAddress(
        String addressId,
        String userEmail,
        String fullName,
        String phone,
        String streetAddress,
        String landmark,
        String city,
        String state,
        String pincode,
        String addressType,
        boolean isDefault
    ) {
        this.addressId = addressId;
        this.userEmail = userEmail;
        this.fullName = fullName;
        this.phone = phone;
        this.streetAddress = streetAddress;
        this.landmark = landmark == null ? "" : landmark;
        this.city = city;
        this.state = state;
        this.pincode = pincode;
        this.addressType = addressType == null || addressType.isEmpty() ? "Home" : addressType;
        this.isDefault = isDefault;
    }

    public String getAddressId() { return addressId; }
    public String getUserEmail() { return userEmail; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getStreetAddress() { return streetAddress; }
    public void setStreetAddress(String streetAddress) { this.streetAddress = streetAddress; }
    public String getLandmark() { return landmark; }
    public void setLandmark(String landmark) { this.landmark = landmark == null ? "" : landmark; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getPincode() { return pincode; }
    public void setPincode(String pincode) { this.pincode = pincode; }
    public String getAddressType() { return addressType; }
    public void setAddressType(String addressType) { this.addressType = addressType; }
    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }

    public String toFormattedAddress() {
        StringBuilder sb = new StringBuilder();
        sb.append(fullName).append(" (").append(phone).append("), ").append(streetAddress);
        if (!landmark.isEmpty()) {
            sb.append(", ").append(landmark);
        }
        sb.append(", ").append(city).append(", ").append(state).append(" - ").append(pincode);
        return sb.toString();
    }

    public String toJson() {
        return "{"
            + "\"addressId\":\"" + Validation.escapeJson(addressId) + "\","
            + "\"fullName\":\"" + Validation.escapeJson(fullName) + "\","
            + "\"phone\":\"" + Validation.escapeJson(phone) + "\","
            + "\"streetAddress\":\"" + Validation.escapeJson(streetAddress) + "\","
            + "\"landmark\":\"" + Validation.escapeJson(landmark) + "\","
            + "\"city\":\"" + Validation.escapeJson(city) + "\","
            + "\"state\":\"" + Validation.escapeJson(state) + "\","
            + "\"pincode\":\"" + Validation.escapeJson(pincode) + "\","
            + "\"addressType\":\"" + Validation.escapeJson(addressType) + "\","
            + "\"isDefault\":" + isDefault + ","
            + "\"formattedAddress\":\"" + Validation.escapeJson(toFormattedAddress()) + "\""
            + "}";
    }
}
