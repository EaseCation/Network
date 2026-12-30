package com.nukkitx.network.raknet;

import io.netty.buffer.ByteBuf;
import io.netty.util.AbstractReferenceCounted;
import io.netty.util.internal.logging.InternalLogger;
import io.netty.util.internal.logging.InternalLoggerFactory;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

import static com.nukkitx.network.raknet.RakNetConstants.*;

@Data
@EqualsAndHashCode(callSuper = false)
@ToString()
public class RakNetDatagram extends AbstractReferenceCounted {
    private static final InternalLogger log = InternalLoggerFactory.getInstance(RakNetDatagram.class);

    final List<EncapsulatedPacket> packets = new ArrayList<>();
    long sendTime;
    long nextSend;
    boolean isValid = true;
    boolean isContinuousSend;
    int sequenceIndex = -1;

    public RakNetDatagram(long sendTime) {
        this.sendTime = sendTime;
    }

    @Override
    public RakNetDatagram retain() {
        super.retain();
        return this;
    }

    @Override
    public RakNetDatagram retain(int increment) {
        super.retain(increment);
        return this;
    }

    @Override
    public RakNetDatagram touch(Object hint) {
        for (EncapsulatedPacket packet : packets) {
            packet.touch(hint);
        }
        return this;
    }

    void decode(ByteBuf buf) {
        if (buf.readableBytes() < RAKNET_DATAGRAM_HEADER_SIZE) {
            isValid = false;
            return;
        }

        byte flags = buf.readByte();
        isValid = (flags & FLAG_VALID) != 0;
        isContinuousSend = (flags & FLAG_CONTINUOUS_SEND) != 0;
        sequenceIndex = buf.readUnsignedMediumLE();
        int decodedPacketStart = packets.size();
        while (buf.isReadable()) {
            EncapsulatedPacket packet = new EncapsulatedPacket();
            if (!packet.decode(buf)) {
                packets.subList(decodedPacketStart, packets.size()).clear();
                isValid = false;
                return;
            }
            packets.add(packet);
        }
    }

    public void encode(ByteBuf buf) {
        byte flags = 0;
        if (isContinuousSend) {
            flags |= FLAG_CONTINUOUS_SEND;
        }
        if (isValid) {
            flags |= FLAG_VALID;
        }
        buf.writeByte(flags);
        buf.writeMediumLE(sequenceIndex);
        for (EncapsulatedPacket packet : packets) {
            packet.encode(buf);
        }
    }

    boolean tryAddPacket(EncapsulatedPacket packet, int mtu) {
        if (this.getSize() + packet.getSize() > mtu - RAKNET_DATAGRAM_HEADER_SIZE) {
            return false;
        }

        packets.add(packet);
        return true;
    }

    @Override
    public boolean release() {
        return super.release();
    }

    @Override
    protected void deallocate() {
        for (EncapsulatedPacket packet : packets) {
            packet.release();
        }
    }

    public int getSize() {
        int size = RAKNET_DATAGRAM_HEADER_SIZE;
        for (EncapsulatedPacket packet : packets) {
            size += packet.getSize();
        }
        return size;
    }
}
