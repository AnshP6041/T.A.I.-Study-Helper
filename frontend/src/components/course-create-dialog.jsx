import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useEffect, useState } from "react";
import { Alert, AlertDescription, AlertTitle } from "./ui/alert";
import { AlertCircleIcon, ChevronDownIcon } from "lucide-react";
import { toast } from "sonner";
import { useCourses } from "@/providers/course-provider";
import { Popover, PopoverContent, PopoverTrigger } from "./ui/popover";
import { HexColorPicker } from "react-colorful";


const CreateCourseDialogue = ({
  isOpen,
  close,
}) => {
  const [title, setTitle] = useState("");
  const [color, setColor] = useState("#ffffff");
  const [colorPickerOpen, setColorPickerOpen] = useState(false);

  const [errorMessage, setErrorMessage] = useState();

  const { createCourse } = useCourses();

  useEffect(() => {
    setTitle("");
    setColor("#ffffff")
  }, [isOpen]);

  const handleCreateCourse = async () => {
    setErrorMessage(undefined);

    try {
      const createCourseRequest = {
        title: title,
        color: color
      };
      await createCourse(createCourseRequest);
      toast.success("Course has been created!");
      close();
    } catch (err) {
      if (err instanceof Error) {
        setErrorMessage(err.message);
      } else if (typeof err === "string") {
        setErrorMessage(err);
      } else {
        setErrorMessage(
          "Create course call failed, is the backend running?",
        );
      }
    }
  };

  const isInputValid = () => title !== undefined && title.length > 1;

  return (
    <Dialog open={isOpen} onOpenChange={(open) => !open && close()}>
      <DialogContent className="dark sm:max-w-[425px] bg-black text-white">
        <DialogHeader>
          <DialogTitle>Create a New Course</DialogTitle>
        </DialogHeader>

        {errorMessage && (
          <Alert variant="destructive" className="bg-black">
            <AlertCircleIcon />
            <AlertTitle>Unable to create course.</AlertTitle>
            <AlertDescription>
              <p>{errorMessage}</p>
            </AlertDescription>
          </Alert>
        )}

        <div className="grid gap-4">
          <div className="grid gap-3">
            <Label htmlFor="name-1">Title</Label>
            <Input
              name="name"
              data-testid="input-course-name"
              onChange={(e) => setTitle(e.target.value)}
            />
          </div>

          <div className="flex gap-4">
            <div>
              <Label htmlFor="color">Color</Label>
              <Popover open={colorPickerOpen} onOpenChange={setColorPickerOpen}>
                <PopoverTrigger asChild>
                  <Button
                    data-testid="button-open-color-picker"
                    variant="outline"
                    id="color"
                    className={`w-48 justify-between font-normal`}
                  >
                    <span className="flex items-center gap-2">
                      <span className="size-4 rounded-sm border" style={{ backgroundColor: color }} />
                      {color}
                    </span>
                    <ChevronDownIcon />
                  </Button>
                </PopoverTrigger>
                <PopoverContent
                  className="w-auto overflow-hidden p-0"
                  align="start"
                >
                  <HexColorPicker
                    color={color}
                    onChange={setColor}
                  />
                </PopoverContent>
              </Popover>
            </div>
          </div>
        </div>
        <DialogFooter>
          <Button onClick={close} variant="outline">
            Cancel
          </Button>
          <Button
            type="submit"
            className="bg-sky-600 text-white"
            disabled={!isInputValid()}
            onClick={handleCreateCourse}
          >
            Create
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default CreateCourseDialogue;
