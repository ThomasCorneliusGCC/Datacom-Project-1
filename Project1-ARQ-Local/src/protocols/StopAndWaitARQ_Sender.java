package protocols;

import java.io.IOException;
import java.util.List;

public class StopAndWaitARQ_Sender {
    private static final byte ACK = 0x06; // ACK
    private static final byte NAK = 0X21; // NAK
    private final NetworkSender sender;
    private char currSeqNumber = 0; // 0 - 255

    public StopAndWaitARQ_Sender(NetworkSender sender){
        this.sender = sender;
        this.currSeqNumber = 0;
    }

    public void transmit(List<BISYNCPacket> packets){
        for (int i = 0; i < packets.size(); i++) {
            BISYNCPacket packet = packets.get(i);
            boolean isLastPacket = (i == packets.size() - 1);

            // TODO: Task 2.a, Your code below
            // Implement Stop-and-Wait: send one packet and block waiting for ACK/NAK
            try {
                    sender.sendPacketWithError(packet, currSeqNumber, isLastPacket);

                    // wait for response from receiver
                    char[] resp = sender.waitForResponse();

                    char respType = resp[0];
                    char respVal = resp[1];

                    if (respType == (char) NAK && respVal == currSeqNumber) {
                        // receiver asked for retransmission of this sequence
                        System.out.println("Sender: received NAK(" + (int)respVal + ") retransmitting last frame " + (int)currSeqNumber);
                        i = i -1;
                    }else {

                        char expectedAck = (char) (((currSeqNumber & 0xFF) + 1) & 0xFF);
                        if (respType == (char) ACK && respVal == expectedAck) {
                            // ACK for this packet received — advance sequence and proceed
                            System.out.println("Sender: received ACK(" + (int) respVal + ") frame " + (int) currSeqNumber + " accepted");
                            currSeqNumber = expectedAck;

                        } else {
                            // Unexpected response; ignore and retransmit
                            System.out.println("Sender: unexpected response (" + (int) respType + ", " + (int) respVal + ") retransmitting frame " + (int) currSeqNumber);
                            i = i -1;
                        }
                    }

                } catch (IOException e) {
                    System.out.println("Error in sending frame: " + e.getMessage());

                    if (e.getMessage() != null && e.getMessage().contains("reset")) {
                        System.out.println("Connection reset by receiver :(");
                        break;

                    }
                    // For other errors, try once more before giving up
                    if (i == packets.size() - 1) {
                        break;
                    }
                }
            }

        System.out.println("Sender: transmission finished");
    }


}
