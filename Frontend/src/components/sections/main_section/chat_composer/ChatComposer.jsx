import ChatInput from "../../../input/chat_input/ChatInput.jsx";
import ModelPicker from "../../../input/model_picker/ModelPicker.jsx";

export default function ChatComposer({
  api,
  localData,
  sending,
  onSend,
  onError,
}) {
  return (
    <div className="chat-composer mx-auto w-full">
      <ChatInput
        disabled={sending}
        onSend={onSend}
        leading={
          <ModelPicker api={api} localData={localData} onError={onError} />
        }
      />
    </div>
  );
}
