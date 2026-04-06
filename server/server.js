/**
 * TECC Signaling Server
 * Mediates WebRTC connection between Google Glass (streamer) and Phone (viewer)
 * Flow: Google Glass → [WebRTC via this server] → Phone → [Cast] → Meta Quest
 */

const express = require('express');
const http = require('http');
const { Server } = require('socket.io');
const cors = require('cors');

const app = express();
const server = http.createServer(app);
const io = new Server(server, {
  cors: {
    origin: '*',
    methods: ['GET', 'POST']
  }
});

app.use(cors());
app.use(express.json());

// Track connected clients
const rooms = new Map(); // roomId → { streamer: socketId, viewers: Set<socketId> }

app.get('/health', (req, res) => {
  res.json({
    status: 'ok',
    rooms: rooms.size,
    uptime: process.uptime()
  });
});

// Serve simple status page
app.get('/', (req, res) => {
  const roomList = Array.from(rooms.entries()).map(([id, room]) => ({
    id,
    hasStreamer: !!room.streamer,
    viewerCount: room.viewers.size
  }));
  res.json({ service: 'TECC Signaling Server', rooms: roomList });
});

io.on('connection', (socket) => {
  console.log(`[+] Client connected: ${socket.id}`);

  // Glass joins as streamer
  socket.on('join-as-streamer', ({ roomId }) => {
    console.log(`[STREAMER] ${socket.id} → room: ${roomId}`);

    if (!rooms.has(roomId)) {
      rooms.set(roomId, { streamer: null, viewers: new Set() });
    }
    const room = rooms.get(roomId);
    room.streamer = socket.id;
    socket.join(roomId);
    socket.data.roomId = roomId;
    socket.data.role = 'streamer';

    // Notify existing viewers that streamer is ready
    socket.to(roomId).emit('streamer-joined', { streamerId: socket.id });
    console.log(`[ROOM ${roomId}] Streamer ready, viewers: ${room.viewers.size}`);
  });

  // Phone joins as viewer
  socket.on('join-as-viewer', ({ roomId }) => {
    console.log(`[VIEWER] ${socket.id} → room: ${roomId}`);

    if (!rooms.has(roomId)) {
      rooms.set(roomId, { streamer: null, viewers: new Set() });
    }
    const room = rooms.get(roomId);
    room.viewers.add(socket.id);
    socket.join(roomId);
    socket.data.roomId = roomId;
    socket.data.role = 'viewer';

    // Tell viewer if streamer is already present
    if (room.streamer) {
      socket.emit('streamer-available', { streamerId: room.streamer });
    } else {
      socket.emit('waiting-for-streamer');
    }
    console.log(`[ROOM ${roomId}] Viewer added, total viewers: ${room.viewers.size}`);
  });

  // WebRTC Signaling: SDP Offer (Glass → Phone)
  socket.on('offer', ({ targetId, sdp }) => {
    console.log(`[OFFER] ${socket.id} → ${targetId}`);
    io.to(targetId).emit('offer', {
      senderId: socket.id,
      sdp
    });
  });

  // WebRTC Signaling: SDP Answer (Phone → Glass)
  socket.on('answer', ({ targetId, sdp }) => {
    console.log(`[ANSWER] ${socket.id} → ${targetId}`);
    io.to(targetId).emit('answer', {
      senderId: socket.id,
      sdp
    });
  });

  // WebRTC Signaling: ICE Candidates
  socket.on('ice-candidate', ({ targetId, candidate }) => {
    io.to(targetId).emit('ice-candidate', {
      senderId: socket.id,
      candidate
    });
  });

  // Handle disconnect
  socket.on('disconnect', () => {
    console.log(`[-] Client disconnected: ${socket.id}`);
    const roomId = socket.data.roomId;
    const role = socket.data.role;

    if (!roomId || !rooms.has(roomId)) return;

    const room = rooms.get(roomId);

    if (role === 'streamer') {
      room.streamer = null;
      // Notify all viewers that stream ended
      socket.to(roomId).emit('streamer-disconnected');
      console.log(`[ROOM ${roomId}] Streamer left`);
    } else if (role === 'viewer') {
      room.viewers.delete(socket.id);
      console.log(`[ROOM ${roomId}] Viewer left, remaining: ${room.viewers.size}`);
    }

    // Cleanup empty rooms
    if (!room.streamer && room.viewers.size === 0) {
      rooms.delete(roomId);
      console.log(`[ROOM ${roomId}] Deleted (empty)`);
    }
  });
});

const PORT = process.env.PORT || 3000;
server.listen(PORT, '0.0.0.0', () => {
  console.log(`TECC Signaling Server running on port ${PORT}`);
  console.log(`Health check: http://localhost:${PORT}/health`);
});
