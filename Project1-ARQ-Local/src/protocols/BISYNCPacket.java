package protocols;

public class BISYNCPacket {
    private static final byte SYN = 0x16;  // SYNC character
    private static final byte STX = 0x02;  // Start of Text
    private static final byte ETX = 0x03;  // End of Text
    private static final byte DLE = 0x10;  // Data Link Escape


    private byte[] header;
    private byte[] stuffedData;  // Stores the byte-stuffed data
    private byte[] originalData; // Stores the original data
    private byte[] trailer;
    public int checksum;
    public boolean isValid; // whether this is a valid BISYNCPacket

    // encapsulation
    public BISYNCPacket(byte[] data) {
        this(data, false); // call the second constructor with stuffed = false
    }
    // encapsulation
    public BISYNCPacket(byte[] data, boolean stuffed) {
        if (!stuffed) { // this is the raw data
            this.originalData = data;
            this.stuffedData = byteStuff(data);
            this.header = createHeader();
            this.checksum = calculateChecksum();
            this.trailer = createTrailer();
            this.isValid = true;
        }else{ // this is the stuffed packet, unpacket it
            isValid = this.fromPacket(data);
        }
    }

    // input: raw data
        // e.g. raw data has 5 bytes with 3 special bytes: 0x01 STX 0x02 SYN DLE
    // output : stuffed data
        // e.g. stuffed data has 8 bytes with 3 extra DLE: 0x01 DLE STX 0x02 DLE SYN DLE DLE
    private byte[] byteStuff(byte[] data) {
        int stuffedSize = data.length;

        for(int i=0; i<data.length; i++){
            if(data[i] == STX || data[i] == SYN || data[i] == DLE || data[i] == ETX){
                stuffedSize ++;
            }
        }
        byte[] stuffed = new byte[stuffedSize];
        int index = 0;
        for(int i = 0; i<data.length; i++){

            if(data[i] == STX || data[i] == SYN || data[i] == DLE || data[i] == ETX){
                stuffed[index] = DLE;
                stuffed[index + 1] = data[i];
                index += 2;
            } else {
                stuffed[index] = data[i];
                index ++;
            }

        }

        return stuffed;
    }

    // input:stuffed data
    // e.g. stuffed data has 8 bytes with 3 extra DLE: 0x01 DLE STX 0x02 DLE SYN DLE DLE
    // output : raw data
    // e.g. raw data has 5 bytes with 3 special bytes: 0x01 STX 0x02 SYN DLE
    private byte[] byteUnstuff(byte[] stuffedData) {
        // TODO: Task 1.b, your code below

        int dataSize = stuffedData.length;
        for(int i=0; i<stuffedData.length; i++){
            if(stuffedData[i] == DLE){
                dataSize--;
                i++;
            }
        }

        byte[] unstuffed = new byte[dataSize];

        int index = 0;
        for(int i = 0; i<stuffedData.length; i++){
            if(stuffedData[i] == DLE){
                i++;
            }
            unstuffed[index] = stuffedData[i];
            index++;
        }


        return unstuffed;
    }

    private byte[] createHeader() {
        // BISYNC header format: SYN SYN STX
        return new byte[]{SYN, SYN, STX};
    }

    private byte[] getHeader(byte[] packet){
        //
        byte[] header = new byte[3];
        System.arraycopy(packet, 0, header, 0, header.length);
        return header;
    }

    private byte[] getTrailerAndSetChecksum(byte[] packet){
        // last three bytes: ETX + checksum
        byte[] trailer = new byte[3];
        trailer[0] = packet[packet.length - 3];
        trailer[1] = packet[packet.length - 2];
        trailer[2] = packet[packet.length - 1];

        checksum = ((trailer[1] & 0xFF) << 8) + (trailer[2] & 0xFF);
        return trailer;
    }

    private byte[] createTrailer() {
        // BISYNC trailer format: ETX + Checksum
        byte[] trailer = new byte[3];
        trailer[0] = ETX;
        trailer[1] = (byte) ((checksum >> 8) & 0xFF);
        trailer[2] = (byte) (checksum & 0xFF);
        return trailer;
    }

    private int calculateChecksum() {
        // Calculate checksum on stuffed data
        long sum = 0;
//        if (stuffedData.length == null){
//            return false;
//        }

        // Process data two bytes at a time
        try{
            for (int i = 0; i < stuffedData.length - 1; i += 2) {
                sum += (stuffedData[i] & 0xFF) << 8;
                sum += stuffedData[i + 1] & 0xFF;
            }

        }catch (NullPointerException e){
            return -1;
        }


        // Handle last byte if data length is odd
        if (stuffedData.length % 2 != 0) {
            sum += (stuffedData[stuffedData.length - 1] & 0xFF) << 8;
        }

        // Add carry bits back to handle overflow
        while ((sum >> 16) != 0) {
            sum = (sum & 0xFFFF) + (sum >> 16);
        }

        // Take one's complement
        return (int) (~sum & 0xFFFF);
    }

    public byte[] getPacket() {
        byte[] packet = new byte[header.length + stuffedData.length + trailer.length];
        System.arraycopy(header, 0, packet, 0, header.length);
        System.arraycopy(stuffedData, 0, packet, header.length, stuffedData.length);
        System.arraycopy(trailer, 0, packet, header.length + stuffedData.length, trailer.length);
        return packet;
    }

    public byte[] getData() {
        return originalData;
    }

    // generate a new BISYNCPacket from a new packet received by the receiver
    public boolean fromPacket(byte[] packet) {

        if(packet == null){
            System.out.println("Received null packet");
            return false;
        }

        // Verify minimum packet size
        if (packet.length < 6) { // 3 bytes header + at least 1 byte data + 3 bytes trailer
            throw new IllegalArgumentException("Packet too small");
        }

        // Verify header
        if (packet[0] != SYN || packet[1] != SYN || packet[2] != STX) {
            // throw new IllegalArgumentException("Invalid header");
            System.out.println("Invalid header");
            return false;
        }
        this.header = getHeader(packet);

        // Verify trailer
        if(packet[packet.length - 3] != ETX){
            // throw new IllegalArgumentException("Invalid trailer");
            System.out.println("ETX not found in trailer");
            return false;
        }
        this.trailer = getTrailerAndSetChecksum(packet);

        // Extract stuffed data
        byte[] stuffedData = new byte[packet.length - 6];
        System.arraycopy(packet, 3, stuffedData, 0, packet.length - 6);
        if(stuffedData != null) {
            System.out.println("stuffedData length: " + stuffedData.length);
        }else{
            System.out.println("what? stuffedData is null");
        }
        this.stuffedData = stuffedData;

        // Get original data
        byte[] unstuffedData = byteUnstuff(stuffedData);
        this.originalData = unstuffedData;

        // Create new packet with unstuffed data
        isValid = isValid();
        return isValid;
    }

    public boolean isValid() {
         return calculateChecksum() == checksum;
//        return isValid;
    }
}
