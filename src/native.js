import { Capacitor, registerPlugin } from '@capacitor/core';
import { App } from '@capacitor/app';
import { LocalNotifications } from '@capacitor/local-notifications';
import { SpeechRecognition } from '@capacitor-community/speech-recognition';
import { TextToSpeech } from '@capacitor-community/text-to-speech';
const VoiceTTS = registerPlugin('VoiceTTS');
const Ocr = registerPlugin('Ocr');
window.Native = { isNative: Capacitor.isNativePlatform(), App, LocalNotifications, SpeechRecognition, TextToSpeech, VoiceTTS, Ocr };
