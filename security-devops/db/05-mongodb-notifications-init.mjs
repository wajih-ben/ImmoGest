// ==============================================================================
// ImmoGest — Base 5 : immogest_notifications (MongoDB Atlas)
// Périmètre : Microservice notification-service (E3) — F-25 à F-27
// Usage : node security-devops/db/05-mongodb-notifications-init.mjs
// ==============================================================================
import fs from "node:fs";
import path from "node:path";
import dns from "node:dns";
import { MongoClient } from "mongodb";

// Evite les erreurs SRV sur certains résolveurs DNS locaux Windows
dns.setServers(["8.8.8.8", "1.1.1.1"]);

function loadMongoUri() {
  if (process.env.MONGODB_ATLAS_URI) return process.env.MONGODB_ATLAS_URI;
  const envPath = path.resolve(process.cwd(), ".env.local");
  if (!fs.existsSync(envPath)) {
    throw new Error("MONGODB_ATLAS_URI introuvable (ni en variable d'env ni dans .env.local).");
  }
  for (const line of fs.readFileSync(envPath, "utf8").split(/\r?\n/)) {
    const trimmed = line.trim();
    if (trimmed.startsWith("MONGODB_ATLAS_URI=")) {
      return trimmed.slice("MONGODB_ATLAS_URI=".length).trim().replace(/^["']|["']$/g, "");
    }
  }
  throw new Error("MONGODB_ATLAS_URI absente dans .env.local.");
}

const uri = loadMongoUri();
const client = new MongoClient(uri, { serverSelectionTimeoutMS: 10000 });

try {
  await client.connect();
  const db = client.db("immogest_notifications");

  const existing = (await db.listCollections().toArray()).map((c) => c.name);

  if (!existing.includes("notifications")) {
    await db.createCollection("notifications");
    console.log("Collection 'notifications' creee.");
  } else {
    console.log("Collection 'notifications' deja existante.");
  }

  if (!existing.includes("event_logs")) {
    await db.createCollection("event_logs");
    console.log("Collection 'event_logs' creee.");
  } else {
    console.log("Collection 'event_logs' deja existante.");
  }

  // Index de performance
  await db.collection("notifications").createIndex(
    { destinataire_id: 1, lu: 1, date_creation: -1 },
    { name: "idx_notif_user_lu_date" }
  );
  await db.collection("event_logs").createIndex(
    { correlation_id: 1 },
    { name: "idx_event_correlation" }
  );
  await db.collection("event_logs").createIndex(
    { received_at: -1 },
    { name: "idx_event_received_at" }
  );

  console.log("Index MongoDB Atlas crees avec succes sur immogest_notifications.");
} finally {
  await client.close();
}
