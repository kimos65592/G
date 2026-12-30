import os
from fastapi import FastAPI, WebSocket, WebSocketDisconnect
from fastapi.middleware.cors import CORSMiddleware
import httpx

app = FastAPI(title="DOOM Voice API")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "")

@app.get("/health")
async def health():
    return {"status": "ok"}

@app.websocket("/ws/voice")
async def voice_ws(ws: WebSocket):
    await ws.accept()
    try:
        while True:
            user_text = await ws.receive_text()
            if not user_text.strip():
                continue

            if GEMINI_API_KEY:
                url = (
                    "https://generativelanguage.googleapis.com/v1beta/models/"
                    f"gemini-2.5-flash:generateContent?key={GEMINI_API_KEY}"
                )
                payload = {
                    "contents": [
                        {
                            "parts": [
                                {
                                    "text": (
                                        "أجب باختصار وبأسلوب مساعد صوتي ذكي: "
                                        f"{user_text}"
                                    )
                                }
                            ]
                        }
                    ]
                }
                async with httpx.AsyncClient(timeout=20) as client:
                    r = await client.post(url, json=payload)
                    data = r.json()
                    reply = (
                        data.get("candidates", [{}])[0]
                        .get("content", {})
                        .get("parts", [{}])[0]
                        .get("text", "حصل خطأ في قراءة الرد.")
                    )
            else:
                reply = "أضف GEMINI_API_KEY في إعدادات الاستضافة أولاً."

            await ws.send_json({"type": "reply", "text": reply})
    except WebSocketDisconnect:
        pass
