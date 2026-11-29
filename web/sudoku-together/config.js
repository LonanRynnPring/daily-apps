// Firebase settings for Sudoku Together.
// Firebase console -> Project settings (gear icon) -> General -> Your apps -> Web app -> "SDK setup and configuration" -> Config.
// These values are not secret: Firebase web settings are meant to be public. The database rules protect the data.
// While this is null the page still works, but only on one device.
window.SUDOKU_FIREBASE = null;

/* It should end up looking like this:
window.SUDOKU_FIREBASE = {
  apiKey: "AIza...",
  authDomain: "your-project.firebaseapp.com",
  databaseURL: "https://your-project-default-rtdb.europe-west1.firebasedatabase.app",
  projectId: "your-project",
  appId: "1:1234567890:web:abc123"
};
*/
